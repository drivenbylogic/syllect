package com.syllect.intelligence.platform.entity;

import com.syllect.intelligence.infrastructure.persistence.EntityRecord;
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
public class EntityResolveCapability implements CapabilityHandler {

    private static final CapabilityDescriptor DESCRIPTOR = new CapabilityDescriptor(
            "entity.resolve",
            "1.0.0",
            "Creates an organization entity and detects deterministic duplicate merge candidates.",
            List.of(
                    new CapabilityField("canonicalName", FieldType.STRING, true, "Organization name"),
                    new CapabilityField("primaryDomain", FieldType.STRING, false, "Primary domain"),
                    new CapabilityField("locationHint", FieldType.STRING, false, "City/country location hint")
            ),
            List.of(
                    new CapabilityField("entityId", FieldType.STRING, true, "Created entity UUID"),
                    new CapabilityField("normalizedName", FieldType.STRING, true, "Normalized entity name")
            ),
            20,
            0
    );

    private final EntityService entityService;
    private final WorkflowRunRepository workflowRunRepository;

    public EntityResolveCapability(EntityService entityService, WorkflowRunRepository workflowRunRepository) {
        this.entityService = entityService;
        this.workflowRunRepository = workflowRunRepository;
    }

    @Override
    public CapabilityDescriptor descriptor() {
        return DESCRIPTOR;
    }

    @Override
    public CapabilityResult execute(Map<String, Object> params, CapabilityContext context) {
        String canonicalName = String.valueOf(params.get("canonicalName")).trim();
        String domain = params.get("primaryDomain") instanceof String s ? s : null;
        String location = params.get("locationHint") instanceof String s ? s : null;

        WorkflowRunEntity wf = workflowRunRepository.findById(context.getWorkflowRunId()).orElseThrow();
        EntityRecord created = entityService.createEntity(
                wf.getOwnerId(), canonicalName, domain, location, List.of(), Map.of(), null);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("entityId", created.getId().toString());
        out.put("canonicalName", created.getCanonicalName());
        out.put("normalizedName", created.getNormalizedName());
        return new CapabilityResult(out);
    }
}
