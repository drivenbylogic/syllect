package com.syllect.intelligence.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "entity_merge_history")
public class EntityMergeHistoryEntity {

    @Id
    private UUID id;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(name = "source_entity_id", nullable = false)
    private UUID sourceEntityId;

    @Column(name = "target_entity_id", nullable = false)
    private UUID targetEntityId;

    @Column(columnDefinition = "TEXT")
    private String reason;

    @Column(name = "snapshot_json", nullable = false, columnDefinition = "TEXT")
    private String snapshotJson;

    @Column(nullable = false)
    private boolean reverted;

    @Column(name = "merged_at", nullable = false, updatable = false)
    private Instant mergedAt;

    @Column(name = "reverted_at")
    private Instant revertedAt;

    protected EntityMergeHistoryEntity() {
    }

    public EntityMergeHistoryEntity(
            UUID id,
            UUID ownerId,
            UUID sourceEntityId,
            UUID targetEntityId,
            String reason,
            String snapshotJson) {
        this.id = id;
        this.ownerId = ownerId;
        this.sourceEntityId = sourceEntityId;
        this.targetEntityId = targetEntityId;
        this.reason = reason;
        this.snapshotJson = snapshotJson;
        this.reverted = false;
    }

    @PrePersist
    void onCreate() {
        this.mergedAt = Instant.now();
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

    public String getReason() {
        return reason;
    }

    public String getSnapshotJson() {
        return snapshotJson;
    }

    public boolean isReverted() {
        return reverted;
    }

    public void setReverted(boolean reverted) {
        this.reverted = reverted;
    }

    public Instant getMergedAt() {
        return mergedAt;
    }

    public Instant getRevertedAt() {
        return revertedAt;
    }

    public void setRevertedAt(Instant revertedAt) {
        this.revertedAt = revertedAt;
    }
}
