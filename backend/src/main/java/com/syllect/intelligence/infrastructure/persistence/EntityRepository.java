package com.syllect.intelligence.infrastructure.persistence;

import com.syllect.intelligence.platform.entity.EntityStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EntityRepository extends JpaRepository<EntityRecord, UUID> {

    Page<EntityRecord> findByOwnerIdAndStatus(UUID ownerId, EntityStatus status, Pageable pageable);

    List<EntityRecord> findByOwnerIdAndStatus(UUID ownerId, EntityStatus status);

    Optional<EntityRecord> findByIdAndOwnerId(UUID id, UUID ownerId);
}
