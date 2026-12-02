package com.syllect.intelligence.api.dto;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.syllect.intelligence.infrastructure.persistence.EntityRecord;
import com.syllect.intelligence.infrastructure.persistence.QualificationResultEntity;
import com.syllect.intelligence.infrastructure.persistence.QualificationReviewAuditEntity;
import com.syllect.intelligence.platform.analysis.QualificationResultService.ResultWithEntity;
import com.syllect.intelligence.platform.analysis.QualificationStatus;
import com.syllect.intelligence.platform.analysis.ReviewStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class ResultsDtos {

    private static final TypeReference<List<Object>> LIST_TYPE = new TypeReference<>() {};

    private ResultsDtos() {
    }

    public record QualifyEntityRequest(
            @NotNull UUID entityId,
            @NotBlank @Size(max = 64) String outcomeModuleId,
            UUID researchRunId,
            UUID workflowRunId,
            Map<String, Double> customWeights,
            Boolean strictHardFilters) {
    }

    public record ReviewResultRequest(
            @NotNull ReviewStatus reviewStatus,
            @Size(max = 2000) String notes) {
    }

    public record ReviewAuditResponse(
            UUID id,
            ReviewStatus previousReviewStatus,
            ReviewStatus newReviewStatus,
            String notes,
            Instant createdAt) {

        public static ReviewAuditResponse from(QualificationReviewAuditEntity a) {
            return new ReviewAuditResponse(
                    a.getId(),
                    a.getPreviousReviewStatus(),
                    a.getNewReviewStatus(),
                    a.getNotes(),
                    a.getCreatedAt()
            );
        }
    }

    public record QualificationResultSummaryResponse(
            UUID id,
            UUID entityId,
            String entityName,
            String primaryDomain,
            String outcomeModuleId,
            String scoreVersion,
            double totalScore,
            QualificationStatus qualificationStatus,
            ReviewStatus reviewStatus,
            String reviewNotes,
            Instant reviewedAt,
            Instant updatedAt) {

        public static QualificationResultSummaryResponse from(ResultWithEntity re) {
            QualificationResultEntity r = re.result();
            EntityRecord e = re.entity();
            return new QualificationResultSummaryResponse(
                    r.getId(),
                    e.getId(),
                    e.getCanonicalName(),
                    e.getPrimaryDomain(),
                    r.getOutcomeModuleId(),
                    r.getScoreVersion(),
                    r.getTotalScore(),
                    r.getQualificationStatus(),
                    r.getReviewStatus(),
                    r.getReviewNotes(),
                    r.getReviewedAt(),
                    r.getUpdatedAt()
            );
        }
    }

    public record QualificationResultDetailResponse(
            UUID id,
            UUID entityId,
            String entityName,
            String primaryDomain,
            UUID researchRunId,
            UUID workflowRunId,
            String outcomeModuleId,
            String scoreVersion,
            double totalScore,
            QualificationStatus qualificationStatus,
            ReviewStatus reviewStatus,
            String reviewNotes,
            Instant reviewedAt,
            List<Object> exclusionReasons,
            List<Object> scoreBreakdown,
            List<Object> observations,
            List<Object> inferences,
            List<Object> recommendations,
            List<Object> uncertaintyNotes,
            List<Object> evidenceIds,
            List<ReviewAuditResponse> auditTrail,
            Instant createdAt,
            Instant updatedAt) {

        public static QualificationResultDetailResponse from(
                ResultWithEntity re,
                List<QualificationReviewAuditEntity> audit,
                ObjectMapper mapper) {
            QualificationResultEntity r = re.result();
            EntityRecord e = re.entity();
            return new QualificationResultDetailResponse(
                    r.getId(),
                    e.getId(),
                    e.getCanonicalName(),
                    e.getPrimaryDomain(),
                    r.getResearchRunId(),
                    r.getWorkflowRunId(),
                    r.getOutcomeModuleId(),
                    r.getScoreVersion(),
                    r.getTotalScore(),
                    r.getQualificationStatus(),
                    r.getReviewStatus(),
                    r.getReviewNotes(),
                    r.getReviewedAt(),
                    readList(r.getExclusionReasonsJson(), mapper),
                    readList(r.getScoreBreakdownJson(), mapper),
                    readList(r.getObservationsJson(), mapper),
                    readList(r.getInferencesJson(), mapper),
                    readList(r.getRecommendationsJson(), mapper),
                    readList(r.getUncertaintyNotesJson(), mapper),
                    readList(r.getEvidenceIdsJson(), mapper),
                    audit.stream().map(ReviewAuditResponse::from).toList(),
                    r.getCreatedAt(),
                    r.getUpdatedAt()
            );
        }

        private static List<Object> readList(String json, ObjectMapper mapper) {
            try {
                return mapper.readValue(json, LIST_TYPE);
            } catch (Exception ex) {
                return List.of();
            }
        }
    }
}
