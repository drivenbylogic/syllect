package com.syllect.intelligence.infrastructure.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AiUsageMetricRepository extends JpaRepository<AiUsageMetricEntity, UUID> {

    List<AiUsageMetricEntity> findTop50ByOwnerIdOrderByCreatedAtDesc(UUID ownerId);
}
