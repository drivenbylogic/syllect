package com.syllect.intelligence.platform.ai.service;

import com.syllect.intelligence.acquisition.adapter.DiscoveryAdapterType;
import com.syllect.intelligence.platform.ai.ModelProfile;
import com.syllect.intelligence.platform.ai.PromptRegistry;
import com.syllect.intelligence.platform.ai.PromptTemplate;
import com.syllect.intelligence.platform.ai.StructuredAiClient;
import com.syllect.intelligence.platform.ai.StructuredAiClient.StructuredResult;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Uses gpt-4o-mini to select the optimal discovery adapters (Google Places, Social X-Ray,
 * YouTube, Reddit, Meta Graph, or Web Search) based on the research objective.
 */
@Service
public class AdapterRouterService {

    private final StructuredAiClient aiClient;
    private final PromptRegistry promptRegistry;

    public AdapterRouterService(StructuredAiClient aiClient, PromptRegistry promptRegistry) {
        this.aiClient = aiClient;
        this.promptRegistry = promptRegistry;
    }

    public RoutingDecision route(UUID ownerId, UUID workflowRunId, String objective, String outcomeProfile) {
        PromptTemplate prompt = promptRegistry.get("adapter-router");
        String userMessage = "Objective: " + objective
                + "\nOutcome Profile: " + (outcomeProfile != null ? outcomeProfile : "commercial-prospecting");

        StructuredResult<RouterPayload> res = aiClient.execute(
                ownerId,
                workflowRunId,
                null,
                "adapter_router",
                prompt,
                ModelProfile.FAST_QUERY,
                userMessage,
                RouterPayload.class,
                () -> deterministicFallback(objective)
        );

        List<DiscoveryAdapterType> parsedAdapters = new ArrayList<>();
        if (res.value().adapters() != null) {
            for (String raw : res.value().adapters()) {
                if (raw == null || raw.isBlank()) {
                    continue;
                }
                try {
                    parsedAdapters.add(DiscoveryAdapterType.valueOf(raw.trim().toUpperCase(Locale.ROOT)));
                } catch (IllegalArgumentException ignored) {
                    // Ignore unknown adapter names emitted by LLM
                }
            }
        }
        if (parsedAdapters.isEmpty()) {
            parsedAdapters.addAll(parseAdapters(deterministicFallback(objective).adapters()));
        }

        List<String> queries = res.value().searchQueries() == null ? List.of() : res.value().searchQueries().stream()
                .filter(q -> q != null && !q.isBlank())
                .map(String::trim)
                .distinct()
                .limit(2)
                .toList();
        if (queries.isEmpty()) {
            queries = List.of(objective.trim());
        }

        return new RoutingDecision(
                parsedAdapters.stream().distinct().toList(),
                Boolean.TRUE.equals(res.value().requireNoWebsite()),
                queries,
                res.value().rationale() != null ? res.value().rationale() : "",
                res.usedFallback()
        );
    }

    private RouterPayload deterministicFallback(String objective) {
        String lower = objective != null ? objective.toLowerCase(Locale.ROOT) : "";
        boolean needsWebsite = lower.contains("no website")
                || lower.contains("without website")
                || lower.contains("without a website")
                || lower.contains("need for a website")
                || lower.contains("need a website")
                || lower.contains("looking for web")
                || lower.contains("lacking online");
        if (needsWebsite) {
            return new RouterPayload(
                    List.of("GOOGLE_PLACES", "SOCIAL_XRAY"),
                    true,
                    List.of(objective.trim()),
                    "Objective targets businesses lacking a website; routing to Google Places and Social X-Ray instead of website scraping."
            );
        }
        return new RouterPayload(
                List.of("WEB_SEARCH"),
                false,
                List.of(objective.trim()),
                "Standard web research objective; routing to web search and document extraction."
        );
    }

    private List<DiscoveryAdapterType> parseAdapters(List<String> raw) {
        List<DiscoveryAdapterType> list = new ArrayList<>();
        for (String r : raw) {
            list.add(DiscoveryAdapterType.valueOf(r));
        }
        return list;
    }

    public record RouterPayload(
            List<String> adapters,
            Boolean requireNoWebsite,
            List<String> searchQueries,
            String rationale) {
    }

    public record RoutingDecision(
            List<DiscoveryAdapterType> adapters,
            boolean requireNoWebsite,
            List<String> searchQueries,
            String rationale,
            boolean usedFallback) {
    }
}
