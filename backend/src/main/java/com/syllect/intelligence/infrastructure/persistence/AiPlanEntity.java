package com.syllect.intelligence.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ai_plans")
public class AiPlanEntity {

    @Id
    private UUID id;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(name = "research_run_id")
    private UUID researchRunId;

    @Column(name = "workflow_run_id")
    private UUID workflowRunId;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String objective;

    @Column(name = "outcome_profile", nullable = false, length = 64)
    private String outcomeProfile;

    @Column(name = "interpreted_json", nullable = false, columnDefinition = "TEXT")
    private String interpretedJson;

    @Column(name = "plan_dag_json", nullable = false, columnDefinition = "TEXT")
    private String planDagJson;

    @Column(columnDefinition = "TEXT")
    private String rationale;

    @Column(name = "prompt_version", nullable = false, length = 32)
    private String promptVersion;

    @Column(name = "model_name", nullable = false, length = 120)
    private String modelName;

    @Column(nullable = false, length = 32)
    private String status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected AiPlanEntity() {
    }

    public AiPlanEntity(
            UUID id,
            UUID ownerId,
            UUID researchRunId,
            UUID workflowRunId,
            String objective,
            String outcomeProfile,
            String interpretedJson,
            String planDagJson,
            String rationale,
            String promptVersion,
            String modelName,
            String status) {
        this.id = id;
        this.ownerId = ownerId;
        this.researchRunId = researchRunId;
        this.workflowRunId = workflowRunId;
        this.objective = objective;
        this.outcomeProfile = outcomeProfile;
        this.interpretedJson = interpretedJson;
        this.planDagJson = planDagJson;
        this.rationale = rationale;
        this.promptVersion = promptVersion;
        this.modelName = modelName;
        this.status = status;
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

    public UUID getResearchRunId() {
        return researchRunId;
    }

    public UUID getWorkflowRunId() {
        return workflowRunId;
    }

    public void setWorkflowRunId(UUID workflowRunId) {
        this.workflowRunId = workflowRunId;
    }

    public String getObjective() {
        return objective;
    }

    public String getOutcomeProfile() {
        return outcomeProfile;
    }

    public String getInterpretedJson() {
        return interpretedJson;
    }

    public String getPlanDagJson() {
        return planDagJson;
    }

    public String getRationale() {
        return rationale;
    }

    public String getPromptVersion() {
        return promptVersion;
    }

    public String getModelName() {
        return modelName;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
