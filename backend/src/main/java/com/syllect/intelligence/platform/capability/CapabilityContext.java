package com.syllect.intelligence.platform.capability;

import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public class CapabilityContext {

    private final UUID workflowRunId;
    private final UUID taskRunId;
    private final String nodeKey;
    private final int attemptNumber;
    private final Map<String, Map<String, Object>> upstreamOutputs;
    private final BooleanSupplier cancelledSupplier;
    private final Consumer<String> logConsumer;

    public CapabilityContext(
            UUID workflowRunId,
            UUID taskRunId,
            String nodeKey,
            int attemptNumber,
            Map<String, Map<String, Object>> upstreamOutputs,
            BooleanSupplier cancelledSupplier,
            Consumer<String> logConsumer) {
        this.workflowRunId = workflowRunId;
        this.taskRunId = taskRunId;
        this.nodeKey = nodeKey;
        this.attemptNumber = attemptNumber;
        this.upstreamOutputs = upstreamOutputs;
        this.cancelledSupplier = cancelledSupplier;
        this.logConsumer = logConsumer;
    }

    public UUID getWorkflowRunId() {
        return workflowRunId;
    }

    public UUID getTaskRunId() {
        return taskRunId;
    }

    public String getNodeKey() {
        return nodeKey;
    }

    public int getAttemptNumber() {
        return attemptNumber;
    }

    public Map<String, Map<String, Object>> getUpstreamOutputs() {
        return upstreamOutputs;
    }

    public boolean isCancelled() {
        return cancelledSupplier.getAsBoolean() || Thread.currentThread().isInterrupted();
    }

    public void log(String message) {
        logConsumer.accept(message);
    }
}
