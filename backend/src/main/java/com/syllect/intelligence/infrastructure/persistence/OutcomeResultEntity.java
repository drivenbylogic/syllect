package com.syllect.intelligence.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "outcome_results")
public class OutcomeResultEntity {

    @Id
    private UUID id;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(name = "research_run_id")
    private UUID researchRunId;

    @Column(name = "workflow_run_id")
    private UUID workflowRunId;

    @Column(name = "entity_id")
    private UUID entityId;

    @Column(name = "outcome_module_id", nullable = false, length = 64)
    private String outcomeModuleId;

    @Column(name = "outcome_module_version", nullable = false, length = 32)
    private String outcomeModuleVersion;

    @Column(name = "schema_version", nullable = false, length = 32)
    private String schemaVersion;

    @Column(name = "qualification_label", nullable = false, length = 32)
    private String qualificationLabel;

    @Column(nullable = false)
    private double score;

    @Column(name = "observations_json", nullable = false, columnDefinition = "TEXT")
    private String observationsJson;

    @Column(name = "inferences_json", nullable = false, columnDefinition = "TEXT")
    private String inferencesJson;

    @Column(name = "recommendations_json", nullable = false, columnDefinition = "TEXT")
    private String recommendationsJson;

    @Column(name = "evidence_ids_json", nullable = false, columnDefinition = "TEXT")
    private String evidenceIdsJson;

    @Column(name = "output_json", nullable = false, columnDefinition = "TEXT")
    private String outputJson;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected OutcomeResultEntity() {
    }

    public OutcomeResultEntity(
            UUID id,
            UUID ownerId,
            UUID researchRunId,
            UUID workflowRunId,
            UUID entityId,
            String outcomeModuleId,
            String outcomeModuleVersion,
            String schemaVersion,
            String qualificationLabel,
            double score,
            String observationsJson,
            String inferencesJson,
            String recommendationsJson,
            String evidenceIdsJson,
            String outputJson) {
        this.id = id;
        this.ownerId = ownerId;
        this.researchRunId = researchRunId;
        this.workflowRunId = workflowRunId;
        this.entityId = entityId;
        this.outcomeModuleId = outcomeModuleId;
        this.outcomeModuleVersion = outcomeModuleVersion;
        this.schemaVersion = schemaVersion;
        this.qualificationLabel = qualificationLabel;
        this.score = score;
        this.observationsJson = observationsJson;
        this.inferencesJson = inferencesJson;
        this.recommendationsJson = recommendationsJson;
        this.evidenceIdsJson = evidenceIdsJson;
        this.outputJson = outputJson;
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

    public UUID getEntityId() {
        return entityId;
    }

    public String getOutcomeModuleId() {
        return outcomeModuleId;
    }

    public String getOutcomeModuleVersion() {
        return outcomeModuleVersion;
    }

    public String getSchemaVersion() {
        return schemaVersion;
    }

    public String getQualificationLabel() {
        return qualificationLabel;
    }

    public double getScore() {
        return score;
    }

    public String getObservationsJson() {
        return observationsJson;
    }

    public String getInferencesJson() {
        return inferencesJson;
    }

    public String getRecommendationsJson() {
        return recommendationsJson;
    }

    public String getEvidenceIdsJson() {
        return evidenceIdsJson;
    }

    public String getOutputJson() {
        return outputJson;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
