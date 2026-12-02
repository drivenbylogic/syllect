package com.syllect.intelligence.acquisition.search;

import com.syllect.intelligence.acquisition.search.DiscoveryService.DiscoveryOutcome;
import com.syllect.intelligence.infrastructure.persistence.SourceEntity;
import com.syllect.intelligence.infrastructure.persistence.WorkflowRunEntity;
import com.syllect.intelligence.infrastructure.persistence.WorkflowRunRepository;
import com.syllect.intelligence.platform.capability.CapabilityContext;
import com.syllect.intelligence.platform.capability.CapabilityDescriptor;
import com.syllect.intelligence.platform.capability.CapabilityField;
import com.syllect.intelligence.platform.capability.CapabilityField.FieldType;
import com.syllect.intelligence.platform.capability.CapabilityHandler;
import com.syllect.intelligence.platform.capability.CapabilityResult;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class DiscoverySearchCapability implements CapabilityHandler {

    private static final CapabilityDescriptor DESCRIPTOR = new CapabilityDescriptor(
            "acquisition.search",
            "1.0.0",
            "Executes a web search query, normalizes and deduplicates candidate URLs, filters via URL policy, and registers sources.",
            List.of(
                    new CapabilityField("query", FieldType.STRING, true, "Search query string"),
                    new CapabilityField("limit", FieldType.INTEGER, false, "Maximum results to fetch (1-20, default 10)")
            ),
            List.of(
                    new CapabilityField("providerId", FieldType.STRING, true, "Search provider identifier"),
                    new CapabilityField("registeredCount", FieldType.INTEGER, true, "Number of registered sources"),
                    new CapabilityField("sourceIds", FieldType.ARRAY, true, "Registered source UUIDs")
            ),
            20,
            1
    );

    private final DiscoveryService discoveryService;
    private final WorkflowRunRepository workflowRunRepository;

    public DiscoverySearchCapability(
            DiscoveryService discoveryService,
            WorkflowRunRepository workflowRunRepository) {
        this.discoveryService = discoveryService;
        this.workflowRunRepository = workflowRunRepository;
    }

    @Override
    public CapabilityDescriptor descriptor() {
        return DESCRIPTOR;
    }

    @Override
    public CapabilityResult execute(Map<String, Object> params, CapabilityContext context) {
        String query = String.valueOf(params.get("query")).trim();
        int limit = params.containsKey("limit") ? ((Number) params.get("limit")).intValue() : 10;

        WorkflowRunEntity wf = workflowRunRepository.findById(context.getWorkflowRunId()).orElseThrow();
        context.log("Executing discovery search for query: " + query);

        DiscoveryOutcome outcome = discoveryService.discover(
                wf.getOwnerId(),
                wf.getId(),
                wf.getResearchRunId(),
                query,
                limit
        );

        context.log("Discovery registered " + outcome.registeredCount() + " source(s) (duplicates="
                + outcome.duplicatesSkipped() + ", policyRejected=" + outcome.policyRejected() + ")");

        return new CapabilityResult(Map.of(
                "providerId", outcome.providerId(),
                "rawCount", outcome.rawCount(),
                "registeredCount", outcome.registeredCount(),
                "duplicatesSkipped", outcome.duplicatesSkipped(),
                "policyRejected", outcome.policyRejected(),
                "sourceIds", outcome.sources().stream().map(s -> s.getId().toString()).toList(),
                "urls", outcome.sources().stream().map(SourceEntity::getUrl).toList()
        ));
    }
}
