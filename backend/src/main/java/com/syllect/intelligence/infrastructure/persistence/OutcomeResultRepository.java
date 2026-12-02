package com.syllect.intelligence.infrastructure.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OutcomeResultRepository extends JpaRepository<OutcomeResultEntity, UUID> {

    Page<OutcomeResultEntity> findByOwnerId(UUID ownerId, Pageable pageable);

    List<OutcomeResultEntity> findByOwnerIdAndOutcomeModuleIdOrderByCreatedAtDesc(
            UUID ownerId, String outcomeModuleId);

    List<OutcomeResultEntity> findByOwnerIdAndEntityIdOrderByCreatedAtDesc(UUID ownerId, UUID entityId);
}
