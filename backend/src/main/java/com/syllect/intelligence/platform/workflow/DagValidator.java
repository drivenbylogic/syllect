package com.syllect.intelligence.platform.workflow;

import com.syllect.intelligence.application.BadRequestException;
import com.syllect.intelligence.platform.capability.CapabilityHandler;
import com.syllect.intelligence.platform.capability.CapabilityRegistry;
import com.syllect.intelligence.platform.workflow.WorkflowDefinitionSpec.WorkflowNodeSpec;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;

@Service
public class DagValidator {

    private static final int MAX_NODES = 100;
    private static final int MAX_TIMEOUT_SECONDS = 300;
    private static final int MAX_RETRIES = 10;

    private final CapabilityRegistry capabilityRegistry;

    public DagValidator(CapabilityRegistry capabilityRegistry) {
        this.capabilityRegistry = capabilityRegistry;
    }

    public void validate(WorkflowDefinitionSpec spec) {
        List<String> errors = new ArrayList<>();
        if (spec == null) {
            throw new BadRequestException("Workflow definition must not be null");
        }
        if (spec.name() == null || spec.name().isBlank()) {
            errors.add("Workflow name must not be blank");
        }
        if (spec.nodes() == null || spec.nodes().isEmpty()) {
            errors.add("Workflow must contain at least one node");
            throw new BadRequestException(String.join("; ", errors));
        }
        if (spec.nodes().size() > MAX_NODES) {
            errors.add("Workflow exceeds maximum node limit of " + MAX_NODES);
        }
        if (spec.budgetMaxTasks() != null && spec.budgetMaxTasks() < spec.nodes().size()) {
            errors.add("budgetMaxTasks must be >= number of nodes");
        }
        if (spec.budgetMaxDurationSeconds() != null && spec.budgetMaxDurationSeconds() < 1) {
            errors.add("budgetMaxDurationSeconds must be >= 1");
        }

        Map<String, WorkflowNodeSpec> byKey = new LinkedHashMap<>();
        for (WorkflowNodeSpec node : spec.nodes()) {
            if (node.nodeKey() == null || node.nodeKey().isBlank()) {
                errors.add("Every node must have a non-blank nodeKey");
                continue;
            }
            if (byKey.containsKey(node.nodeKey())) {
                errors.add("Duplicate nodeKey: " + node.nodeKey());
                continue;
            }
            byKey.put(node.nodeKey(), node);

            CapabilityHandler handler = capabilityRegistry.find(node.capabilityId()).orElse(null);
            if (handler == null) {
                errors.add("Node '" + node.nodeKey() + "' references unknown capability: " + node.capabilityId());
            } else {
                errors.addAll(capabilityRegistry.validateParams(node.capabilityId(), node.params()));
            }

            if (node.timeoutSeconds() != null
                    && (node.timeoutSeconds() < 1 || node.timeoutSeconds() > MAX_TIMEOUT_SECONDS)) {
                errors.add("Node '" + node.nodeKey() + "' timeoutSeconds must be between 1 and "
                        + MAX_TIMEOUT_SECONDS);
            }
            if (node.maxRetries() != null && (node.maxRetries() < 0 || node.maxRetries() > MAX_RETRIES)) {
                errors.add("Node '" + node.nodeKey() + "' maxRetries must be between 0 and " + MAX_RETRIES);
            }
        }

        // Validate dependencies and check for cycles using Kahn's algorithm
        Map<String, Integer> inDegree = new HashMap<>();
        Map<String, List<String>> dependents = new HashMap<>();
        for (String key : byKey.keySet()) {
            inDegree.put(key, 0);
            dependents.put(key, new ArrayList<>());
        }

        for (WorkflowNodeSpec node : byKey.values()) {
            List<String> deps = node.dependsOn() == null ? List.of() : node.dependsOn();
            Set<String> seenDeps = new HashSet<>();
            for (String dep : deps) {
                if (dep.equals(node.nodeKey())) {
                    errors.add("Node '" + node.nodeKey() + "' cannot depend on itself");
                    continue;
                }
                if (!byKey.containsKey(dep)) {
                    errors.add("Node '" + node.nodeKey() + "' depends on unknown node '" + dep + "'");
                    continue;
                }
                if (seenDeps.add(dep)) {
                    dependents.get(dep).add(node.nodeKey());
                    inDegree.put(node.nodeKey(), inDegree.get(node.nodeKey()) + 1);
                }
            }
            if (node.conditionType() == ConditionType.ON_ANY_SUCCESS && deps.isEmpty()) {
                errors.add("Node '" + node.nodeKey() + "' uses ON_ANY_SUCCESS without any dependencies");
            }
        }

        if (errors.isEmpty()) {
            Deque<String> queue = new ArrayDeque<>();
            for (Map.Entry<String, Integer> entry : inDegree.entrySet()) {
                if (entry.getValue() == 0) {
                    queue.add(entry.getKey());
                }
            }
            int visited = 0;
            while (!queue.isEmpty()) {
                String current = queue.poll();
                visited++;
                for (String next : dependents.get(current)) {
                    int remaining = inDegree.get(next) - 1;
                    inDegree.put(next, remaining);
                    if (remaining == 0) {
                        queue.add(next);
                    }
                }
            }
            if (visited != byKey.size()) {
                errors.add("Workflow DAG contains a cycle");
            }
        }

        if (!errors.isEmpty()) {
            throw new BadRequestException(String.join("; ", errors));
        }
    }
}
