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
public class QueryGeneratorService {

    private final StructuredAiClient aiClient;
    private final PromptRegistry promptRegistry;

    public QueryGeneratorService(StructuredAiClient aiClient, PromptRegistry promptRegistry) {
        this.aiClient = aiClient;
        this.promptRegistry = promptRegistry;
    }

    public List<String> generateQueries(UUID ownerId, UUID workflowRunId, String objective, int maxQueries) {
        int boundedMax = Math.max(1, Math.min(maxQueries, 5));
        PromptTemplate prompt = promptRegistry.get("query-generator");
        StructuredResult<QueryList> result = aiClient.execute(
                ownerId,
                workflowRunId,
                null,
                "query_generator",
                prompt,
                ModelProfile.FAST_QUERY,
                "Objective: " + objective + "\nMax queries: " + boundedMax,
                QueryList.class,
                () -> new QueryList(List.of(objective.trim()))
        );
        if (result.value().queries() == null) {
            return List.of(objective.trim());
        }
        return result.value().queries().stream()
                .filter(q -> q != null && !q.isBlank())
                .map(String::trim)
                .distinct()
                .limit(boundedMax)
                .toList();
    }

    public record QueryList(List<String> queries) {
    }
}
