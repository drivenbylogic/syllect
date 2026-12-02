package com.syllect.intelligence.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ai_evaluations")
public class AiEvaluationEntity {

    @Id
    private UUID id;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(name = "workflow_run_id")
    private UUID workflowRunId;

    @Column(name = "evaluation_type", nullable = false, length = 64)
    private String evaluationType;

    @Column(nullable = false)
    private double score;

    @Column(nullable = false)
    private boolean passed;

    @Column(name = "details_json", nullable = false, columnDefinition = "TEXT")
    private String detailsJson;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected AiEvaluationEntity() {
    }

    public AiEvaluationEntity(
            UUID id,
            UUID ownerId,
            UUID workflowRunId,
            String evaluationType,
            double score,
            boolean passed,
            String detailsJson) {
        this.id = id;
        this.ownerId = ownerId;
        this.workflowRunId = workflowRunId;
        this.evaluationType = evaluationType;
        this.score = score;
        this.passed = passed;
        this.detailsJson = detailsJson;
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

    public String getEvaluationType() {
        return evaluationType;
    }

    public double getScore() {
        return score;
    }

    public boolean isPassed() {
        return passed;
    }

    public String getDetailsJson() {
        return detailsJson;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
