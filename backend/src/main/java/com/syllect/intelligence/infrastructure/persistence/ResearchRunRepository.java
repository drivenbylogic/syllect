package com.syllect.intelligence.infrastructure.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ResearchRunRepository extends JpaRepository<ResearchRunEntity, UUID> {
    Page<ResearchRunEntity> findByProjectIdAndOwnerId(UUID projectId, UUID ownerId, Pageable pageable);

    Page<ResearchRunEntity> findByOwnerId(UUID ownerId, Pageable pageable);

    Optional<ResearchRunEntity> findByIdAndOwnerId(UUID id, UUID ownerId);
}
