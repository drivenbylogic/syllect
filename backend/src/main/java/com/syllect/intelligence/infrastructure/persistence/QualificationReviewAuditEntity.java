package com.syllect.intelligence.infrastructure.persistence;

import com.syllect.intelligence.platform.analysis.ReviewStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "qualification_review_audit")
public class QualificationReviewAuditEntity {

    @Id
    private UUID id;

    @Column(name = "qualification_result_id", nullable = false)
    private UUID qualificationResultId;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_review_status", nullable = false, length = 32)
    private ReviewStatus previousReviewStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_review_status", nullable = false, length = 32)
    private ReviewStatus newReviewStatus;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected QualificationReviewAuditEntity() {
    }

    public QualificationReviewAuditEntity(
            UUID id,
            UUID qualificationResultId,
            UUID ownerId,
            ReviewStatus previousReviewStatus,
            ReviewStatus newReviewStatus,
            String notes) {
        this.id = id;
        this.qualificationResultId = qualificationResultId;
        this.ownerId = ownerId;
        this.previousReviewStatus = previousReviewStatus;
        this.newReviewStatus = newReviewStatus;
        this.notes = notes;
    }

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getQualificationResultId() {
        return qualificationResultId;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public ReviewStatus getPreviousReviewStatus() {
        return previousReviewStatus;
    }

    public ReviewStatus getNewReviewStatus() {
        return newReviewStatus;
    }

    public String getNotes() {
        return notes;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
