package com.syllect.intelligence.infrastructure.persistence;

import com.syllect.intelligence.application.ResearchRunStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "research_runs")
public class ResearchRunEntity {

    @Id
    private UUID id;

    @Column(name = "project_id", nullable = false)
    private UUID projectId;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String objective;

    @Column(name = "outcome_profile", nullable = false, length = 64)
    private String outcomeProfile;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private ResearchRunStatus status;

    @Column(name = "outcome_inputs_json", columnDefinition = "TEXT")
    private String outcomeInputsJson;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ResearchRunEntity() {
    }

    public ResearchRunEntity(
            UUID id,
            UUID projectId,
            UUID ownerId,
            String objective,
            String outcomeProfile,
            ResearchRunStatus status) {
        this.id = id;
        this.projectId = projectId;
        this.ownerId = ownerId;
        this.objective = objective;
        this.outcomeProfile = outcomeProfile;
        this.status = status;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getProjectId() {
        return projectId;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public String getObjective() {
        return objective;
    }

    public String getOutcomeProfile() {
        return outcomeProfile;
    }

    public ResearchRunStatus getStatus() {
        return status;
    }

    public void setStatus(ResearchRunStatus status) {
        this.status = status;
    }

    public String getOutcomeInputsJson() {
        return outcomeInputsJson;
    }

    public void setOutcomeInputsJson(String outcomeInputsJson) {
        this.outcomeInputsJson = outcomeInputsJson;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
