package com.syllect.intelligence.infrastructure.persistence;

import com.syllect.intelligence.platform.analysis.QualificationStatus;
import com.syllect.intelligence.platform.analysis.ReviewStatus;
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
@Table(name = "qualification_results")
public class QualificationResultEntity {

    @Id
    private UUID id;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(name = "research_run_id")
    private UUID researchRunId;

    @Column(name = "workflow_run_id")
    private UUID workflowRunId;

    @Column(name = "entity_id", nullable = false)
    private UUID entityId;

    @Column(name = "outcome_module_id", nullable = false, length = 64)
    private String outcomeModuleId;

    @Column(name = "score_version", nullable = false, length = 32)
    private String scoreVersion;

    @Column(name = "total_score", nullable = false)
    private double totalScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "qualification_status", nullable = false, length = 32)
    private QualificationStatus qualificationStatus;

    @Column(name = "exclusion_reasons_json", nullable = false, columnDefinition = "TEXT")
    private String exclusionReasonsJson;

    @Column(name = "score_breakdown_json", nullable = false, columnDefinition = "TEXT")
    private String scoreBreakdownJson;

    @Column(name = "observations_json", nullable = false, columnDefinition = "TEXT")
    private String observationsJson;

    @Column(name = "inferences_json", nullable = false, columnDefinition = "TEXT")
    private String inferencesJson;

    @Column(name = "recommendations_json", nullable = false, columnDefinition = "TEXT")
    private String recommendationsJson;

    @Column(name = "uncertainty_notes_json", nullable = false, columnDefinition = "TEXT")
    private String uncertaintyNotesJson;

    @Column(name = "evidence_ids_json", nullable = false, columnDefinition = "TEXT")
    private String evidenceIdsJson;

    @Enumerated(EnumType.STRING)
    @Column(name = "review_status", nullable = false, length = 32)
    private ReviewStatus reviewStatus;

    @Column(name = "review_notes", columnDefinition = "TEXT")
    private String reviewNotes;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected QualificationResultEntity() {
    }

    public QualificationResultEntity(
            UUID id,
            UUID ownerId,
            UUID researchRunId,
            UUID workflowRunId,
            UUID entityId,
            String outcomeModuleId,
            String scoreVersion,
            double totalScore,
            QualificationStatus qualificationStatus,
            String exclusionReasonsJson,
            String scoreBreakdownJson,
            String observationsJson,
            String inferencesJson,
            String recommendationsJson,
            String uncertaintyNotesJson,
            String evidenceIdsJson) {
        this.id = id;
        this.ownerId = ownerId;
        this.researchRunId = researchRunId;
        this.workflowRunId = workflowRunId;
        this.entityId = entityId;
        this.outcomeModuleId = outcomeModuleId;
        this.scoreVersion = scoreVersion;
        this.totalScore = totalScore;
        this.qualificationStatus = qualificationStatus;
        this.exclusionReasonsJson = exclusionReasonsJson;
        this.scoreBreakdownJson = scoreBreakdownJson;
        this.observationsJson = observationsJson;
        this.inferencesJson = inferencesJson;
        this.recommendationsJson = recommendationsJson;
        this.uncertaintyNotesJson = uncertaintyNotesJson;
        this.evidenceIdsJson = evidenceIdsJson;
        this.reviewStatus = ReviewStatus.PENDING;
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

    public String getScoreVersion() {
        return scoreVersion;
    }

    public double getTotalScore() {
        return totalScore;
    }

    public QualificationStatus getQualificationStatus() {
        return qualificationStatus;
    }

    public String getExclusionReasonsJson() {
        return exclusionReasonsJson;
    }

    public String getScoreBreakdownJson() {
        return scoreBreakdownJson;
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

    public String getUncertaintyNotesJson() {
        return uncertaintyNotesJson;
    }

    public String getEvidenceIdsJson() {
        return evidenceIdsJson;
    }

    public ReviewStatus getReviewStatus() {
        return reviewStatus;
    }

    public void setReviewStatus(ReviewStatus reviewStatus) {
        this.reviewStatus = reviewStatus;
    }

    public String getReviewNotes() {
        return reviewNotes;
    }

    public void setReviewNotes(String reviewNotes) {
        this.reviewNotes = reviewNotes;
    }

    public Instant getReviewedAt() {
        return reviewedAt;
    }

    public void setReviewedAt(Instant reviewedAt) {
        this.reviewedAt = reviewedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
