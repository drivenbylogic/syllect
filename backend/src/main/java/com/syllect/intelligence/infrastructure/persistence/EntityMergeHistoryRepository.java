package com.syllect.intelligence.infrastructure.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EntityMergeHistoryRepository extends JpaRepository<EntityMergeHistoryEntity, UUID> {

    Optional<EntityMergeHistoryEntity> findByIdAndOwnerId(UUID id, UUID ownerId);

    List<EntityMergeHistoryEntity> findByOwnerIdOrderByMergedAtDesc(UUID ownerId);
}
