package com.syllect.intelligence.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "entity_relationships")
public class EntityRelationshipEntity {

    @Id
    private UUID id;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(name = "from_entity_id", nullable = false)
    private UUID fromEntityId;

    @Column(name = "to_entity_id", nullable = false)
    private UUID toEntityId;

    @Column(name = "relationship_type", nullable = false, length = 64)
    private String relationshipType;

    @Column(name = "source_id")
    private UUID sourceId;

    @Column(nullable = false)
    private double confidence;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected EntityRelationshipEntity() {
    }

    public EntityRelationshipEntity(
            UUID id,
            UUID ownerId,
            UUID fromEntityId,
            UUID toEntityId,
            String relationshipType,
            UUID sourceId,
            double confidence) {
        this.id = id;
        this.ownerId = ownerId;
        this.fromEntityId = fromEntityId;
        this.toEntityId = toEntityId;
        this.relationshipType = relationshipType;
        this.sourceId = sourceId;
        this.confidence = confidence;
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

    public UUID getFromEntityId() {
        return fromEntityId;
    }

    public void setFromEntityId(UUID fromEntityId) {
        this.fromEntityId = fromEntityId;
    }

    public UUID getToEntityId() {
        return toEntityId;
    }

    public void setToEntityId(UUID toEntityId) {
        this.toEntityId = toEntityId;
    }

    public String getRelationshipType() {
        return relationshipType;
    }

    public UUID getSourceId() {
        return sourceId;
    }

    public double getConfidence() {
        return confidence;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
