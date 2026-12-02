package com.syllect.intelligence.infrastructure.persistence;

import com.syllect.intelligence.platform.entity.MergeCandidateStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EntityMergeCandidateRepository extends JpaRepository<EntityMergeCandidateEntity, UUID> {

    List<EntityMergeCandidateEntity> findByOwnerIdAndStatusOrderByMatchScoreDesc(
            UUID ownerId, MergeCandidateStatus status);

    Optional<EntityMergeCandidateEntity> findByIdAndOwnerId(UUID id, UUID ownerId);
}
