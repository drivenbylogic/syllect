package com.syllect.intelligence.infrastructure.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QualificationResultRepository extends JpaRepository<QualificationResultEntity, UUID> {

    List<QualificationResultEntity> findByOwnerIdOrderByTotalScoreDesc(UUID ownerId);

    Optional<QualificationResultEntity> findByIdAndOwnerId(UUID id, UUID ownerId);
}
