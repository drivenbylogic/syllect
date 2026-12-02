package com.syllect.intelligence.api.dto;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.syllect.intelligence.infrastructure.persistence.DocumentEntity;
import com.syllect.intelligence.infrastructure.persistence.DocumentSectionEntity;
import com.syllect.intelligence.platform.source.DocumentStatus;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class DocumentDtos {

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};
    private static final TypeReference<List<String>> LIST_TYPE = new TypeReference<>() {};

    private DocumentDtos() {
    }

    public record DocumentSummaryResponse(
            UUID id,
            UUID sourceId,
            UUID workflowRunId,
            String detectedMimeType,
            String processingVersion,
            DocumentStatus status,
            String title,
            String language,
            Integer pageCount,
            int sectionCount,
            int normalizedCharCount,
            String contentHash,
            String failureReason,
            Instant processedAt,
            Instant createdAt) {

        public static DocumentSummaryResponse from(DocumentEntity entity) {
            return new DocumentSummaryResponse(
                    entity.getId(),
                    entity.getSourceId(),
                    entity.getWorkflowRunId(),
                    entity.getDetectedMimeType(),
                    entity.getProcessingVersion(),
                    entity.getStatus(),
                    entity.getTitle(),
                    entity.getLanguage(),
                    entity.getPageCount(),
                    entity.getSectionCount(),
                    entity.getNormalizedCharCount(),
                    entity.getContentHash(),
                    entity.getFailureReason(),
                    entity.getProcessedAt(),
                    entity.getCreatedAt()
            );
        }
    }

    public record DocumentSectionResponse(
            UUID id,
            int sectionIndex,
            String heading,
            String locator,
            String normalizedText,
            int charCount) {

        public static DocumentSectionResponse from(DocumentSectionEntity entity) {
            return new DocumentSectionResponse(
                    entity.getId(),
                    entity.getSectionIndex(),
                    entity.getHeading(),
                    entity.getLocator(),
                    entity.getNormalizedText(),
                    entity.getCharCount()
            );
        }
    }

    public record DocumentDetailResponse(
            UUID id,
            UUID sourceId,
            UUID workflowRunId,
            String detectedMimeType,
            String processingVersion,
            DocumentStatus status,
            String title,
            String language,
            Integer pageCount,
            int sectionCount,
            int normalizedCharCount,
            String contentHash,
            String artifactKey,
            String normalizedTextPreview,
            Map<String, Object> metadata,
            List<String> links,
            Map<String, Object> extractedData,
            String failureReason,
            Instant processedAt,
            Instant createdAt,
            List<DocumentSectionResponse> sections) {

        public static DocumentDetailResponse from(
                DocumentEntity entity,
                List<DocumentSectionEntity> sections,
                ObjectMapper mapper) {
            return new DocumentDetailResponse(
                    entity.getId(),
                    entity.getSourceId(),
                    entity.getWorkflowRunId(),
                    entity.getDetectedMimeType(),
                    entity.getProcessingVersion(),
                    entity.getStatus(),
                    entity.getTitle(),
                    entity.getLanguage(),
                    entity.getPageCount(),
                    entity.getSectionCount(),
                    entity.getNormalizedCharCount(),
                    entity.getContentHash(),
                    entity.getArtifactKey(),
                    entity.getNormalizedTextPreview(),
                    readMap(entity.getMetadataJson(), mapper),
                    readList(entity.getLinksJson(), mapper),
                    readMap(entity.getExtractedDataJson(), mapper),
                    entity.getFailureReason(),
                    entity.getProcessedAt(),
                    entity.getCreatedAt(),
                    sections.stream().map(DocumentSectionResponse::from).toList()
            );
        }
    }

    private static Map<String, Object> readMap(String json, ObjectMapper mapper) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return mapper.readValue(json, MAP_TYPE);
        } catch (Exception e) {
            return Map.of();
        }
    }

    private static List<String> readList(String json, ObjectMapper mapper) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return mapper.readValue(json, LIST_TYPE);
        } catch (Exception e) {
            return List.of();
        }
    }
}
