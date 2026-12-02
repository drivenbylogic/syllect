package com.syllect.intelligence.api.dto;

import com.syllect.intelligence.infrastructure.persistence.SourceEntity;
import com.syllect.intelligence.platform.source.AcquisitionMethod;
import com.syllect.intelligence.platform.source.SourceStatus;
import com.syllect.intelligence.platform.source.SourceType;
import java.time.Instant;
import java.util.UUID;

public record SourceResponse(
        UUID id,
        UUID workflowRunId,
        UUID researchRunId,
        String url,
        String canonicalUrl,
        String domain,
        SourceType sourceType,
        AcquisitionMethod acquisitionMethod,
        SourceStatus status,
        Integer httpStatus,
        String contentType,
        String contentHash,
        String title,
        String textExcerpt,
        String failureReason,
        Instant discoveredAt,
        Instant retrievedAt,
        Instant createdAt) {

    public static SourceResponse from(SourceEntity entity) {
        return new SourceResponse(
                entity.getId(),
                entity.getWorkflowRunId(),
                entity.getResearchRunId(),
                entity.getUrl(),
                entity.getCanonicalUrl(),
                entity.getDomain(),
                entity.getSourceType(),
                entity.getAcquisitionMethod(),
                entity.getStatus(),
                entity.getHttpStatus(),
                entity.getContentType(),
                entity.getContentHash(),
                entity.getTitle(),
                entity.getTextExcerpt(),
                entity.getFailureReason(),
                entity.getDiscoveredAt(),
                entity.getRetrievedAt(),
                entity.getCreatedAt()
        );
    }
}
