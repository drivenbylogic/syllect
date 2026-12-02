package com.syllect.intelligence.infrastructure.persistence;

import com.syllect.intelligence.platform.evidence.EvidenceStance;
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
@Table(name = "claim_evidence")
public class ClaimEvidenceEntity {

    @Id
    private UUID id;

    @Column(name = "claim_id", nullable = false)
    private UUID claimId;

    @Column(name = "evidence_id", nullable = false)
    private UUID evidenceId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private EvidenceStance stance;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ClaimEvidenceEntity() {
    }

    public ClaimEvidenceEntity(UUID id, UUID claimId, UUID evidenceId, EvidenceStance stance) {
        this.id = id;
        this.claimId = claimId;
        this.evidenceId = evidenceId;
        this.stance = stance;
    }

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getClaimId() {
        return claimId;
    }

    public UUID getEvidenceId() {
        return evidenceId;
    }

    public EvidenceStance getStance() {
        return stance;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
