package com.syllect.intelligence.infrastructure.persistence;

import com.syllect.intelligence.platform.entity.MergeCandidateStatus;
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
@Table(name = "entity_merge_candidates")
public class EntityMergeCandidateEntity {

    @Id
    private UUID id;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(name = "source_entity_id", nullable = false)
    private UUID sourceEntityId;

    @Column(name = "target_entity_id", nullable = false)
    private UUID targetEntityId;

    @Column(name = "match_score", nullable = false)
    private double matchScore;

    @Column(name = "match_reasons_json", nullable = false, columnDefinition = "TEXT")
    private String matchReasonsJson;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private MergeCandidateStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected EntityMergeCandidateEntity() {
    }

    public EntityMergeCandidateEntity(
            UUID id,
            UUID ownerId,
            UUID sourceEntityId,
            UUID targetEntityId,
            double matchScore,
            String matchReasonsJson) {
        this.id = id;
        this.ownerId = ownerId;
        this.sourceEntityId = sourceEntityId;
        this.targetEntityId = targetEntityId;
        this.matchScore = matchScore;
        this.matchReasonsJson = matchReasonsJson;
        this.status = MergeCandidateStatus.PENDING_REVIEW;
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

    public UUID getSourceEntityId() {
        return sourceEntityId;
    }

    public UUID getTargetEntityId() {
        return targetEntityId;
    }

    public double getMatchScore() {
        return matchScore;
    }

    public String getMatchReasonsJson() {
        return matchReasonsJson;
    }

    public MergeCandidateStatus getStatus() {
        return status;
    }

    public void setStatus(MergeCandidateStatus status) {
        this.status = status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
