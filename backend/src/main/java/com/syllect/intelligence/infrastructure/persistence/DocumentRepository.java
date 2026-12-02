package com.syllect.intelligence.infrastructure.persistence;

import com.syllect.intelligence.platform.source.DocumentStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DocumentRepository extends JpaRepository<DocumentEntity, UUID> {

    Page<DocumentEntity> findByOwnerId(UUID ownerId, Pageable pageable);

    Page<DocumentEntity> findByOwnerIdAndStatus(UUID ownerId, DocumentStatus status, Pageable pageable);

    List<DocumentEntity> findBySourceIdAndOwnerIdOrderByCreatedAtDesc(UUID sourceId, UUID ownerId);

    Optional<DocumentEntity> findByIdAndOwnerId(UUID id, UUID ownerId);
}
