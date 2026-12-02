package com.syllect.intelligence.infrastructure.persistence;

import com.syllect.intelligence.platform.evidence.ProvenanceType;
import com.syllect.intelligence.platform.evidence.VerificationStatus;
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
@Table(name = "claims")
public class ClaimEntity {

    @Id
    private UUID id;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(name = "entity_id", nullable = false)
    private UUID entityId;

    @Column(nullable = false, length = 120)
    private String predicate;

    @Column(name = "claim_value", nullable = false, columnDefinition = "TEXT")
    private String claimValue;

    @Column(name = "normalized_value", nullable = false, length = 512)
    private String normalizedValue;

    @Enumerated(EnumType.STRING)
    @Column(name = "provenance_type", nullable = false, length = 32)
    private ProvenanceType provenanceType;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", nullable = false, length = 32)
    private VerificationStatus verificationStatus;

    @Column(nullable = false)
    private double confidence;

    @Column(name = "observed_at", nullable = false)
    private Instant observedAt;

    @Column(name = "fresh_until")
    private Instant freshUntil;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ClaimEntity() {
    }

    public ClaimEntity(
            UUID id,
            UUID ownerId,
            UUID entityId,
            String predicate,
            String claimValue,
            String normalizedValue,
            ProvenanceType provenanceType,
            VerificationStatus verificationStatus,
            double confidence,
            Instant observedAt,
            Instant freshUntil) {
        this.id = id;
        this.ownerId = ownerId;
        this.entityId = entityId;
        this.predicate = predicate;
        this.claimValue = claimValue;
        this.normalizedValue = normalizedValue;
        this.provenanceType = provenanceType;
        this.verificationStatus = verificationStatus;
        this.confidence = confidence;
        this.observedAt = observedAt;
        this.freshUntil = freshUntil;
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

    public UUID getEntityId() {
        return entityId;
    }

    public void setEntityId(UUID entityId) {
        this.entityId = entityId;
    }

    public String getPredicate() {
        return predicate;
    }

    public String getClaimValue() {
        return claimValue;
    }

    public String getNormalizedValue() {
        return normalizedValue;
    }

    public ProvenanceType getProvenanceType() {
        return provenanceType;
    }

    public VerificationStatus getVerificationStatus() {
        return verificationStatus;
    }

    public void setVerificationStatus(VerificationStatus verificationStatus) {
        this.verificationStatus = verificationStatus;
    }

    public double getConfidence() {
        return confidence;
    }

    public void setConfidence(double confidence) {
        this.confidence = confidence;
    }

    public Instant getObservedAt() {
        return observedAt;
    }

    public Instant getFreshUntil() {
        return freshUntil;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
