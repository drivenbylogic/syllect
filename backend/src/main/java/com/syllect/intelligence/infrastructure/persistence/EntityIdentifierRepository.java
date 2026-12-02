package com.syllect.intelligence.infrastructure.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EntityIdentifierRepository extends JpaRepository<EntityIdentifierEntity, UUID> {

    List<EntityIdentifierEntity> findByEntityId(UUID entityId);

    boolean existsByEntityIdAndIdTypeAndNormalizedValue(UUID entityId, String idType, String normalizedValue);
}
