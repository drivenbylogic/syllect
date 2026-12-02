package com.syllect.intelligence.infrastructure.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QualificationReviewAuditRepository extends JpaRepository<QualificationReviewAuditEntity, UUID> {

    List<QualificationReviewAuditEntity> findByQualificationResultIdOrderByCreatedAtDesc(UUID qualificationResultId);
}
