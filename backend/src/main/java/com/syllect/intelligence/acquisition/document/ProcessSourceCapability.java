package com.syllect.intelligence.acquisition.document;

import com.syllect.intelligence.infrastructure.persistence.DocumentEntity;
import com.syllect.intelligence.infrastructure.persistence.WorkflowRunEntity;
import com.syllect.intelligence.infrastructure.persistence.WorkflowRunRepository;
import com.syllect.intelligence.platform.capability.CapabilityContext;
import com.syllect.intelligence.platform.capability.CapabilityDescriptor;
import com.syllect.intelligence.platform.capability.CapabilityExecutionException;
import com.syllect.intelligence.platform.capability.CapabilityField;
import com.syllect.intelligence.platform.capability.CapabilityField.FieldType;
import com.syllect.intelligence.platform.capability.CapabilityHandler;
import com.syllect.intelligence.platform.capability.CapabilityResult;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class ProcessSourceCapability implements CapabilityHandler {

    private static final CapabilityDescriptor DESCRIPTOR = new CapabilityDescriptor(
            "processing.document",
            "1.0.0",
            "Fetches and normalizes HTML, PDF, or text content for a registered source into document sections.",
            List.of(
                    new CapabilityField("sourceId", FieldType.STRING, false,
                            "Source UUID (optional if an upstream acquisition.fetch node provides sourceId)")
            ),
            List.of(
                    new CapabilityField("documentId", FieldType.STRING, true, "Persisted document UUID"),
                    new CapabilityField("status", FieldType.STRING, true, "PROCESSED, FAILED, or UNSUPPORTED"),
                    new CapabilityField("detectedMimeType", FieldType.STRING, true, "Detected MIME type"),
                    new CapabilityField("sectionCount", FieldType.INTEGER, true, "Normalized section count")
            ),
            45,
            1
    );

    private final DocumentProcessingService processingService;
    private final WorkflowRunRepository workflowRunRepository;

    public ProcessSourceCapability(
            DocumentProcessingService processingService,
            WorkflowRunRepository workflowRunRepository) {
        this.processingService = processingService;
        this.workflowRunRepository = workflowRunRepository;
    }

    @Override
    public CapabilityDescriptor descriptor() {
        return DESCRIPTOR;
    }

    @Override
    public CapabilityResult execute(Map<String, Object> params, CapabilityContext context) {
        String sourceIdStr = resolveSourceId(params, context);
        UUID sourceId;
        try {
            sourceId = UUID.fromString(sourceIdStr);
        } catch (IllegalArgumentException e) {
            throw new CapabilityExecutionException("Invalid sourceId UUID: " + sourceIdStr, false, e);
        }

        WorkflowRunEntity wf = workflowRunRepository.findById(context.getWorkflowRunId()).orElseThrow();
        context.log("Processing document for source " + sourceId);

        DocumentEntity doc = processingService.fetchAndProcessSource(wf.getOwnerId(), wf.getId(), sourceId);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("documentId", doc.getId().toString());
        out.put("sourceId", doc.getSourceId().toString());
        out.put("status", doc.getStatus().name());
        out.put("detectedMimeType", doc.getDetectedMimeType());
        out.put("processingVersion", doc.getProcessingVersion());
        out.put("sectionCount", doc.getSectionCount());
        out.put("normalizedCharCount", doc.getNormalizedCharCount());
        if (doc.getFailureReason() != null) {
            out.put("failureReason", doc.getFailureReason());
        }
        return new CapabilityResult(out);
    }

    private String resolveSourceId(Map<String, Object> params, CapabilityContext context) {
        Object explicit = params.get("sourceId");
        if (explicit instanceof String s && !s.isBlank()) {
            return s.trim();
        }
        for (Map<String, Object> upstream : context.getUpstreamOutputs().values()) {
            Object id = upstream.get("sourceId");
            if (id instanceof String s && !s.isBlank()) {
                return s.trim();
            }
        }
        throw new CapabilityExecutionException("sourceId parameter or upstream sourceId output is required", false);
    }
}
