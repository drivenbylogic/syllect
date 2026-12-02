package com.syllect.intelligence.infrastructure.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EntityAliasRepository extends JpaRepository<EntityAliasEntity, UUID> {

    List<EntityAliasEntity> findByEntityId(UUID entityId);
}
