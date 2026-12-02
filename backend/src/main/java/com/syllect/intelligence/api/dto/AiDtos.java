package com.syllect.intelligence.api.dto;

import com.syllect.intelligence.infrastructure.persistence.AiEvaluationEntity;
import com.syllect.intelligence.infrastructure.persistence.AiPlanEntity;
import com.syllect.intelligence.infrastructure.persistence.AiUsageMetricEntity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class AiDtos {

    private AiDtos() {
    }

    public record CreateAiPlanRequest(
            @NotBlank @Size(min = 4, max = 4000) String objective,
            @NotBlank @Size(max = 64) String outcomeProfile,
            UUID researchRunId,
            boolean execute) {
    }

    public record ExtractDocumentClaimsRequest(
            @NotNull UUID entityId) {
    }

    public record AiPlanResponse(
            UUID id,
            UUID researchRunId,
            UUID workflowRunId,
            String objective,
            String outcomeProfile,
            String interpretedJson,
            String planDagJson,
            String rationale,
            String promptVersion,
            String modelName,
            String status,
            Instant createdAt) {

        public static AiPlanResponse from(AiPlanEntity p) {
            return new AiPlanResponse(
                    p.getId(),
                    p.getResearchRunId(),
                    p.getWorkflowRunId(),
                    p.getObjective(),
                    p.getOutcomeProfile(),
                    p.getInterpretedJson(),
                    p.getPlanDagJson(),
                    p.getRationale(),
                    p.getPromptVersion(),
                    p.getModelName(),
                    p.getStatus(),
                    p.getCreatedAt()
            );
        }
    }

    public record AiUsageResponse(
            UUID id,
            String taskKey,
            String promptId,
            String promptVersion,
            String modelProfile,
            String providerId,
            String modelName,
            int inputTokens,
            int outputTokens,
            long latencyMs,
            double estimatedCostUsd,
            String status,
            String errorMessage,
            Instant createdAt) {

        public static AiUsageResponse from(AiUsageMetricEntity m) {
            return new AiUsageResponse(
                    m.getId(),
                    m.getTaskKey(),
                    m.getPromptId(),
                    m.getPromptVersion(),
                    m.getModelProfile(),
                    m.getProviderId(),
                    m.getModelName(),
                    m.getInputTokens(),
                    m.getOutputTokens(),
                    m.getLatencyMs(),
                    m.getEstimatedCostUsd(),
                    m.getStatus(),
                    m.getErrorMessage(),
                    m.getCreatedAt()
            );
        }
    }

    public record AiUsageSummaryResponse(
            long totalCalls,
            int totalInputTokens,
            int totalOutputTokens,
            double totalEstimatedCostUsd,
            List<AiUsageResponse> recentCalls) {
    }

    public record AiEvaluationResponse(
            UUID id,
            UUID workflowRunId,
            String evaluationType,
            double score,
            boolean passed,
            String detailsJson,
            Instant createdAt) {

        public static AiEvaluationResponse from(AiEvaluationEntity e) {
            return new AiEvaluationResponse(
                    e.getId(),
                    e.getWorkflowRunId(),
                    e.getEvaluationType(),
                    e.getScore(),
                    e.isPassed(),
                    e.getDetailsJson(),
                    e.getCreatedAt()
            );
        }
    }
}
