package com.syllect.intelligence.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "entity_identifiers")
public class EntityIdentifierEntity {

    @Id
    private UUID id;

    @Column(name = "entity_id", nullable = false)
    private UUID entityId;

    @Column(name = "id_type", nullable = false, length = 64)
    private String idType;

    @Column(name = "id_value", nullable = false, length = 255)
    private String idValue;

    @Column(name = "normalized_value", nullable = false, length = 255)
    private String normalizedValue;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected EntityIdentifierEntity() {
    }

    public EntityIdentifierEntity(UUID id, UUID entityId, String idType, String idValue, String normalizedValue) {
        this.id = id;
        this.entityId = entityId;
        this.idType = idType;
        this.idValue = idValue;
        this.normalizedValue = normalizedValue;
    }

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getEntityId() {
        return entityId;
    }

    public void setEntityId(UUID entityId) {
        this.entityId = entityId;
    }

    public String getIdType() {
        return idType;
    }

    public String getIdValue() {
        return idValue;
    }

    public String getNormalizedValue() {
        return normalizedValue;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
