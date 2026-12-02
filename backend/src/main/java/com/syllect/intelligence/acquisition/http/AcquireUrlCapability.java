package com.syllect.intelligence.acquisition.http;

import com.syllect.intelligence.infrastructure.persistence.SourceEntity;
import com.syllect.intelligence.infrastructure.persistence.WorkflowRunEntity;
import com.syllect.intelligence.infrastructure.persistence.WorkflowRunRepository;
import com.syllect.intelligence.platform.capability.CapabilityContext;
import com.syllect.intelligence.platform.capability.CapabilityDescriptor;
import com.syllect.intelligence.platform.capability.CapabilityField;
import com.syllect.intelligence.platform.capability.CapabilityField.FieldType;
import com.syllect.intelligence.platform.capability.CapabilityHandler;
import com.syllect.intelligence.platform.capability.CapabilityResult;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class AcquireUrlCapability implements CapabilityHandler {

    private static final CapabilityDescriptor DESCRIPTOR = new CapabilityDescriptor(
            "acquisition.fetch",
            "1.0.0",
            "Fetches a permitted HTTP/HTTPS URL with SSRF protection, parses HTML, and optionally falls back to Playwright rendering.",
            List.of(
                    new CapabilityField("url", FieldType.STRING, true, "Target HTTP/HTTPS URL"),
                    new CapabilityField("allowBrowserFallback", FieldType.BOOLEAN, false,
                            "Whether to escalate to Playwright if static HTML appears JS-gated (default false)")
            ),
            List.of(
                    new CapabilityField("sourceId", FieldType.STRING, true, "Persisted source UUID"),
                    new CapabilityField("status", FieldType.STRING, true, "Source acquisition status"),
                    new CapabilityField("acquisitionMethod", FieldType.STRING, true, "HTTP or BROWSER"),
                    new CapabilityField("title", FieldType.STRING, false, "Extracted page title")
            ),
            30,
            1
    );

    private final AcquisitionService acquisitionService;
    private final WorkflowRunRepository workflowRunRepository;

    public AcquireUrlCapability(
            AcquisitionService acquisitionService,
            WorkflowRunRepository workflowRunRepository) {
        this.acquisitionService = acquisitionService;
        this.workflowRunRepository = workflowRunRepository;
    }

    @Override
    public CapabilityDescriptor descriptor() {
        return DESCRIPTOR;
    }

    @Override
    public CapabilityResult execute(Map<String, Object> params, CapabilityContext context) {
        String url = String.valueOf(params.get("url")).trim();
        boolean allowBrowserFallback = Boolean.TRUE.equals(params.get("allowBrowserFallback"));

        WorkflowRunEntity wf = workflowRunRepository.findById(context.getWorkflowRunId()).orElseThrow();
        context.log("Acquiring URL: " + url + " (browserFallback=" + allowBrowserFallback + ")");

        SourceEntity source = acquisitionService.acquireUrl(
                wf.getOwnerId(),
                wf.getId(),
                wf.getResearchRunId(),
                url,
                allowBrowserFallback
        );

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("sourceId", source.getId().toString());
        out.put("url", source.getUrl());
        out.put("canonicalUrl", source.getCanonicalUrl());
        out.put("status", source.getStatus().name());
        out.put("acquisitionMethod", source.getAcquisitionMethod().name());
        out.put("httpStatus", source.getHttpStatus());
        out.put("contentHash", source.getContentHash());
        out.put("title", source.getTitle());
        return new CapabilityResult(out);
    }
}
