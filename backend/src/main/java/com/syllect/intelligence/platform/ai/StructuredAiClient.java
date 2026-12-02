package com.syllect.intelligence.platform.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.syllect.intelligence.infrastructure.persistence.AiUsageMetricEntity;
import com.syllect.intelligence.infrastructure.persistence.AiUsageMetricRepository;
import com.syllect.intelligence.platform.policy.GovernanceService;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.stereotype.Service;

/**
 * Executes structured JSON AI requests with schema validation, correction-retry budgets,
 * deterministic fallback, and persistent usage/cost/latency recording.
 */
@Service
public class StructuredAiClient {

    private static final int MAX_CORRECTION_RETRIES = 2;

    private final AiGateway aiGateway;
    private final AiUsageMetricRepository usageRepository;
    private final GovernanceService governanceService;
    private final ObjectMapper objectMapper;

    public StructuredAiClient(
            AiGateway aiGateway,
            AiUsageMetricRepository usageRepository,
            GovernanceService governanceService,
            ObjectMapper objectMapper) {
        this.aiGateway = aiGateway;
        this.usageRepository = usageRepository;
        this.governanceService = governanceService;
        this.objectMapper = objectMapper;
    }

    public <T> StructuredResult<T> execute(
            UUID ownerId,
            UUID workflowRunId,
            UUID researchRunId,
            String taskKey,
            PromptTemplate prompt,
            ModelProfile profile,
            String userMessage,
            Class<T> targetType,
            Supplier<T> fallbackSupplier) {
        governanceService.assertAiAllowed(ownerId);
        if (!aiGateway.isConfigured()) {
            T fallback = fallbackSupplier.get();
            usageRepository.save(new AiUsageMetricEntity(
                    UUID.randomUUID(), ownerId, workflowRunId, researchRunId,
                    taskKey, prompt.id(), prompt.version(), profile.name(),
                    aiGateway.providerId(), profile.getDefaultModel(),
                    0, 0, 0L, 0.0, "FALLBACK", "Provider not configured; used deterministic fallback"
            ));
            return new StructuredResult<>(fallback, profile.getDefaultModel(), prompt.version(), true, 0.0);
        }

        String currentMessage = userMessage;
        String lastError = null;
        double totalCost = 0.0;

        for (int attempt = 0; attempt <= MAX_CORRECTION_RETRIES; attempt++) {
            long start = System.currentTimeMillis();
            try {
                AiCompletionResponse response = aiGateway.complete(
                        new AiCompletionRequest(taskKey, prompt, profile, currentMessage));
                totalCost += response.estimatedCostUsd();

                String cleanedJson = stripMarkdownFences(response.content());
                T parsed = objectMapper.readValue(cleanedJson, targetType);

                usageRepository.save(new AiUsageMetricEntity(
                        UUID.randomUUID(), ownerId, workflowRunId, researchRunId,
                        taskKey, prompt.id(), prompt.version(), profile.name(),
                        response.providerId(), response.modelName(),
                        response.inputTokens(), response.outputTokens(),
                        response.latencyMs(), response.estimatedCostUsd(), "SUCCESS", null
                ));
                return new StructuredResult<>(parsed, response.modelName(), prompt.version(), false, totalCost);
            } catch (AiGatewayException ex) {
                lastError = ex.getMessage();
                usageRepository.save(new AiUsageMetricEntity(
                        UUID.randomUUID(), ownerId, workflowRunId, researchRunId,
                        taskKey, prompt.id(), prompt.version(), profile.name(),
                        aiGateway.providerId(), profile.getDefaultModel(),
                        0, 0, System.currentTimeMillis() - start, 0.0, "FAILED", lastError
                ));
                if (!ex.isRetryable()) {
                    break;
                }
            } catch (Exception parseEx) {
                lastError = "Invalid structured JSON output: " + parseEx.getMessage();
                usageRepository.save(new AiUsageMetricEntity(
                        UUID.randomUUID(), ownerId, workflowRunId, researchRunId,
                        taskKey, prompt.id(), prompt.version(), profile.name(),
                        aiGateway.providerId(), profile.getDefaultModel(),
                        0, 0, System.currentTimeMillis() - start, 0.0, "FAILED", lastError
                ));
                currentMessage = userMessage + "\n\nCORRECTION REQUIRED: Previous output was invalid JSON ("
                        + parseEx.getMessage() + "). Return ONLY valid JSON matching the requested schema.";
            }
        }

        if (fallbackSupplier != null) {
            T fallback = fallbackSupplier.get();
            usageRepository.save(new AiUsageMetricEntity(
                    UUID.randomUUID(), ownerId, workflowRunId, researchRunId,
                    taskKey, prompt.id(), prompt.version(), profile.name(),
                    aiGateway.providerId(), profile.getDefaultModel(),
                    0, 0, 0L, 0.0, "FALLBACK", lastError
            ));
            return new StructuredResult<>(fallback, profile.getDefaultModel(), prompt.version(), true, totalCost);
        }

        throw new AiGatewayException("AI structured output failed after retries: " + lastError, false);
    }

    private String stripMarkdownFences(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            if (firstNewline >= 0) {
                trimmed = trimmed.substring(firstNewline + 1);
            }
            if (trimmed.endsWith("```")) {
                trimmed = trimmed.substring(0, trimmed.length() - 3);
            }
        }
        return trimmed.trim();
    }

    public record StructuredResult<T>(
            T value,
            String modelName,
            String promptVersion,
            boolean usedFallback,
            double totalEstimatedCostUsd) {
    }
}
