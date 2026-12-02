package com.syllect.intelligence.platform.workflow;

import java.util.List;
import java.util.Map;

public record WorkflowDefinitionSpec(
        String name,
        Integer version,
        List<WorkflowNodeSpec> nodes,
        Integer budgetMaxTasks,
        Integer budgetMaxDurationSeconds) {

    public record WorkflowNodeSpec(
            String nodeKey,
            String capabilityId,
            Map<String, Object> params,
            List<String> dependsOn,
            ConditionType conditionType,
            Integer timeoutSeconds,
            Integer maxRetries,
            Boolean requiresApproval) {
    }
}
