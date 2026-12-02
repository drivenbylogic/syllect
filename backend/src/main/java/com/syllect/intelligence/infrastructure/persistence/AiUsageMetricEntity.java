package com.syllect.intelligence.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ai_usage_metrics")
public class AiUsageMetricEntity {

    @Id
    private UUID id;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(name = "workflow_run_id")
    private UUID workflowRunId;

    @Column(name = "research_run_id")
    private UUID researchRunId;

    @Column(name = "task_key", nullable = false, length = 100)
    private String taskKey;

    @Column(name = "prompt_id", nullable = false, length = 120)
    private String promptId;

    @Column(name = "prompt_version", nullable = false, length = 32)
    private String promptVersion;

    @Column(name = "model_profile", nullable = false, length = 64)
    private String modelProfile;

    @Column(name = "provider_id", nullable = false, length = 64)
    private String providerId;

    @Column(name = "model_name", nullable = false, length = 120)
    private String modelName;

    @Column(name = "input_tokens", nullable = false)
    private int inputTokens;

    @Column(name = "output_tokens", nullable = false)
    private int outputTokens;

    @Column(name = "latency_ms", nullable = false)
    private long latencyMs;

    @Column(name = "estimated_cost_usd", nullable = false)
    private double estimatedCostUsd;

    @Column(nullable = false, length = 32)
    private String status;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected AiUsageMetricEntity() {
    }

    public AiUsageMetricEntity(
            UUID id,
            UUID ownerId,
            UUID workflowRunId,
            UUID researchRunId,
            String taskKey,
            String promptId,
            String promptVersion,
            String modelProfile,
            String providerId,
            String modelName,
            int inputTokens,
            int outputTokens,
            long latencyMs,
            double estimatedCostUsd,
            String status,
            String errorMessage) {
        this.id = id;
        this.ownerId = ownerId;
        this.workflowRunId = workflowRunId;
        this.researchRunId = researchRunId;
        this.taskKey = taskKey;
        this.promptId = promptId;
        this.promptVersion = promptVersion;
        this.modelProfile = modelProfile;
        this.providerId = providerId;
        this.modelName = modelName;
        this.inputTokens = inputTokens;
        this.outputTokens = outputTokens;
        this.latencyMs = latencyMs;
        this.estimatedCostUsd = estimatedCostUsd;
        this.status = status;
        this.errorMessage = errorMessage;
    }

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public UUID getWorkflowRunId() {
        return workflowRunId;
    }

    public UUID getResearchRunId() {
        return researchRunId;
    }

    public String getTaskKey() {
        return taskKey;
    }

    public String getPromptId() {
        return promptId;
    }

    public String getPromptVersion() {
        return promptVersion;
    }

    public String getModelProfile() {
        return modelProfile;
    }

    public String getProviderId() {
        return providerId;
    }

    public String getModelName() {
        return modelName;
    }

    public int getInputTokens() {
        return inputTokens;
    }

    public int getOutputTokens() {
        return outputTokens;
    }

    public long getLatencyMs() {
        return latencyMs;
    }

    public double getEstimatedCostUsd() {
        return estimatedCostUsd;
    }

    public String getStatus() {
        return status;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
