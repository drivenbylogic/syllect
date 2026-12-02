package com.syllect.intelligence.platform.ai.service;

import com.syllect.intelligence.platform.ai.ModelProfile;
import com.syllect.intelligence.platform.ai.PromptRegistry;
import com.syllect.intelligence.platform.ai.PromptTemplate;
import com.syllect.intelligence.platform.ai.StructuredAiClient;
import com.syllect.intelligence.platform.ai.StructuredAiClient.StructuredResult;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class ObjectiveInterpreterService {

    private final StructuredAiClient aiClient;
    private final PromptRegistry promptRegistry;

    public ObjectiveInterpreterService(StructuredAiClient aiClient, PromptRegistry promptRegistry) {
        this.aiClient = aiClient;
        this.promptRegistry = promptRegistry;
    }

    public StructuredResult<InterpretedObjective> interpret(
            UUID ownerId, UUID researchRunId, String objective, String outcomeProfile) {
        PromptTemplate prompt = promptRegistry.get("objective-interpreter");
        String userMessage = "Outcome Profile: " + outcomeProfile + "\nObjective: " + objective;

        StructuredResult<InterpretedObjective> result = aiClient.execute(
                ownerId,
                null,
                researchRunId,
                "objective_interpreter",
                prompt,
                ModelProfile.ECONOMICAL_CLASSIFICATION,
                userMessage,
                InterpretedObjective.class,
                () -> new InterpretedObjective(
                        objective.trim(),
                        "ORGANIZATION",
                        List.of("official_public_sources_only", "bounded_budget"),
                        List.of("entities", "claims", "evidence"),
                        8,
                        300
                )
        );

        InterpretedObjective raw = result.value();
        InterpretedObjective bounded = new InterpretedObjective(
                raw.goalSummary() != null && !raw.goalSummary().isBlank() ? raw.goalSummary() : objective.trim(),
                raw.targetEntityType() != null ? raw.targetEntityType() : "ORGANIZATION",
                raw.constraints() != null ? raw.constraints() : List.of(),
                raw.desiredOutputs() != null ? raw.desiredOutputs() : List.of(),
                Math.max(1, Math.min(raw.maxTasksBudget() > 0 ? raw.maxTasksBudget() : 8, 20)),
                Math.max(30, Math.min(raw.maxDurationSeconds() > 0 ? raw.maxDurationSeconds() : 300, 600))
        );

        return new StructuredResult<>(
                bounded, result.modelName(), result.promptVersion(), result.usedFallback(), result.totalEstimatedCostUsd());
    }

    public record InterpretedObjective(
            String goalSummary,
            String targetEntityType,
            List<String> constraints,
            List<String> desiredOutputs,
            int maxTasksBudget,
            int maxDurationSeconds) {
    }
}
