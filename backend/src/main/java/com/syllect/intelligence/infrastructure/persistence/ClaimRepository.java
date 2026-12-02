package com.syllect.intelligence.infrastructure.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClaimRepository extends JpaRepository<ClaimEntity, UUID> {

    List<ClaimEntity> findByEntityIdAndOwnerIdOrderByCreatedAtDesc(UUID entityId, UUID ownerId);

    List<ClaimEntity> findByEntityIdAndOwnerIdAndPredicate(UUID entityId, UUID ownerId, String predicate);

    Optional<ClaimEntity> findByIdAndOwnerId(UUID id, UUID ownerId);
}
