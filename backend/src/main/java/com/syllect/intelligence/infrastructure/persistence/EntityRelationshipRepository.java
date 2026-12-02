package com.syllect.intelligence.infrastructure.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EntityRelationshipRepository extends JpaRepository<EntityRelationshipEntity, UUID> {

    List<EntityRelationshipEntity> findByOwnerIdAndFromEntityIdOrOwnerIdAndToEntityId(
            UUID ownerId1, UUID fromId, UUID ownerId2, UUID toId);
}
