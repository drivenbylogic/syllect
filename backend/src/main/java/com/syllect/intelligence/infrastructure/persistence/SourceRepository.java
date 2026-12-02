package com.syllect.intelligence.infrastructure.persistence;

import com.syllect.intelligence.platform.source.SourceStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SourceRepository extends JpaRepository<SourceEntity, UUID> {

    Page<SourceEntity> findByOwnerId(UUID ownerId, Pageable pageable);

    Page<SourceEntity> findByOwnerIdAndStatus(UUID ownerId, SourceStatus status, Pageable pageable);

    List<SourceEntity> findByWorkflowRunIdAndOwnerIdOrderByCreatedAtDesc(UUID workflowRunId, UUID ownerId);

    Optional<SourceEntity> findByIdAndOwnerId(UUID id, UUID ownerId);
}
