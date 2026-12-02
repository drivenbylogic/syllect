package com.syllect.intelligence.infrastructure.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AiEvaluationRepository extends JpaRepository<AiEvaluationEntity, UUID> {

    List<AiEvaluationEntity> findTop25ByOwnerIdOrderByCreatedAtDesc(UUID ownerId);
}
