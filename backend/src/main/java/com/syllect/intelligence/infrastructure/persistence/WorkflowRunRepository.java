package com.syllect.intelligence.infrastructure.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkflowRunRepository extends JpaRepository<WorkflowRunEntity, UUID> {

    Page<WorkflowRunEntity> findByOwnerId(UUID ownerId, Pageable pageable);

    Optional<WorkflowRunEntity> findByIdAndOwnerId(UUID id, UUID ownerId);
}
