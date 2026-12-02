package com.syllect.intelligence.infrastructure.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EvidenceRepository extends JpaRepository<EvidenceEntity, UUID> {

    Optional<EvidenceEntity> findByIdAndOwnerId(UUID id, UUID ownerId);

    List<EvidenceEntity> findByOwnerIdAndSourceId(UUID ownerId, UUID sourceId);

    List<EvidenceEntity> findByOwnerIdOrderByCreatedAtDesc(UUID ownerId);
}
