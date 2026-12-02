package com.syllect.intelligence.infrastructure.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClaimEvidenceRepository extends JpaRepository<ClaimEvidenceEntity, UUID> {

    List<ClaimEvidenceEntity> findByClaimId(UUID claimId);

    List<ClaimEvidenceEntity> findByEvidenceId(UUID evidenceId);

    boolean existsByClaimIdAndEvidenceId(UUID claimId, UUID evidenceId);
}
