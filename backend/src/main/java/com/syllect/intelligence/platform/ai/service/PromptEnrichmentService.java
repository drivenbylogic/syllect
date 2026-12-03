package com.syllect.intelligence.platform.ai.service;

import com.syllect.intelligence.platform.ai.ModelProfile;
import com.syllect.intelligence.platform.ai.PromptRegistry;
import com.syllect.intelligence.platform.ai.PromptTemplate;
import com.syllect.intelligence.platform.ai.StructuredAiClient;
import com.syllect.intelligence.platform.ai.StructuredAiClient.StructuredResult;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Enriches raw user objectives via gpt-4o-mini (ModelProfile.FAST_QUERY) using predetermined
 * completeness rules before manual project creation or AI Studio planning.
 */
@Service
public class PromptEnrichmentService {

    private static final int MAX_ENRICHED_LENGTH = 3800;

    private final StructuredAiClient aiClient;
    private final PromptRegistry promptRegistry;

    public PromptEnrichmentService(StructuredAiClient aiClient, PromptRegistry promptRegistry) {
        this.aiClient = aiClient;
        this.promptRegistry = promptRegistry;
    }

    public EnrichmentResult enrichObjective(
            UUID ownerId,
            UUID researchRunId,
            String rawObjective,
            String outcomeProfile) {
        String trimmed = rawObjective == null ? "" : rawObjective.trim();
        if (trimmed.isBlank()) {
            return new EnrichmentResult("", "", true);
        }

        PromptTemplate prompt = promptRegistry.get("prompt-enricher");
        String profile = (outcomeProfile != null && !outcomeProfile.isBlank())
                ? outcomeProfile.trim()
                : "commercial-prospecting";

        String userMessage = "Raw Operator Objective: " + trimmed
                + "\nOutcome Profile: " + profile;

        StructuredResult<EnrichedPromptPayload> res = aiClient.execute(
                ownerId,
                null,
                researchRunId,
                "prompt_enricher",
                prompt,
                ModelProfile.FAST_QUERY,
                userMessage,
                EnrichedPromptPayload.class,
                () -> new EnrichedPromptPayload(trimmed, "organization", "unspecified", List.of())
        );

        String enriched = res.value().enrichedObjective();
        if (enriched == null || enriched.isBlank()) {
            enriched = trimmed;
        } else {
            enriched = enriched.trim();
            if (enriched.length() > MAX_ENRICHED_LENGTH) {
                enriched = enriched.substring(0, MAX_ENRICHED_LENGTH).trim();
            }
        }
        return new EnrichmentResult(enriched, trimmed, res.usedFallback());
    }

    public record EnrichedPromptPayload(
            String enrichedObjective,
            String targetEntityType,
            String geography,
            List<String> missingInfoAssumptions) {
    }

    public record EnrichmentResult(
            String enrichedObjective,
            String originalObjective,
            boolean usedFallback) {
    }
}
