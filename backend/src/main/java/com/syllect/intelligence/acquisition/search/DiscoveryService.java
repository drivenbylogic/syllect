package com.syllect.intelligence.acquisition.search;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.syllect.intelligence.acquisition.http.UrlPolicyException;
import com.syllect.intelligence.acquisition.http.UrlPolicyValidator;
import com.syllect.intelligence.acquisition.http.UrlPolicyValidator.ValidatedUrl;
import com.syllect.intelligence.infrastructure.persistence.SourceEntity;
import com.syllect.intelligence.infrastructure.persistence.SourceRepository;
import com.syllect.intelligence.platform.policy.GovernanceService;
import com.syllect.intelligence.platform.source.AcquisitionMethod;
import com.syllect.intelligence.platform.source.SourceStatus;
import com.syllect.intelligence.platform.source.SourceType;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Executes search discovery, normalizes/deduplicates URLs, filters via {@link UrlPolicyValidator},
 * and registers {@link SourceEntity} records.
 */
@Service
public class DiscoveryService {

    private final SearchProvider searchProvider;
    private final UrlPolicyValidator urlPolicyValidator;
    private final SourceRepository sourceRepository;
    private final GovernanceService governanceService;
    private final ObjectMapper objectMapper;

    public DiscoveryService(
            SearchProvider searchProvider,
            UrlPolicyValidator urlPolicyValidator,
            SourceRepository sourceRepository,
            GovernanceService governanceService,
            ObjectMapper objectMapper) {
        this.searchProvider = searchProvider;
        this.urlPolicyValidator = urlPolicyValidator;
        this.sourceRepository = sourceRepository;
        this.governanceService = governanceService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public DiscoveryOutcome discover(UUID ownerId, UUID workflowRunId, UUID researchRunId, String query, int limit) {
        governanceService.assertAcquisitionAllowed();
        List<SearchResult> rawResults = searchProvider.search(query, limit);
        Set<String> seenNormalizedUrls = new LinkedHashSet<>();
        List<SourceEntity> registered = new ArrayList<>();
        int duplicatesSkipped = 0;
        int policyRejected = 0;

        for (SearchResult item : rawResults) {
            ValidatedUrl validated;
            try {
                validated = urlPolicyValidator.validate(item.url());
            } catch (UrlPolicyException ex) {
                policyRejected++;
                continue;
            }

            String normalizedUrl = validated.uri().toString();
            if (!seenNormalizedUrls.add(normalizedUrl)) {
                duplicatesSkipped++;
                continue;
            }

            SourceEntity entity = new SourceEntity(
                    UUID.randomUUID(),
                    ownerId,
                    workflowRunId,
                    researchRunId,
                    normalizedUrl,
                    validated.host(),
                    SourceType.SEARCH_RESULT,
                    AcquisitionMethod.NONE,
                    SourceStatus.DISCOVERED,
                    Instant.now()
            );
            entity.setTitle(item.title());
            entity.setTextExcerpt(item.snippet());
            entity.setMetadataJson(toJson(Map.of(
                    "provider", item.providerId(),
                    "rank", item.rank(),
                    "query", query
            )));
            registered.add(sourceRepository.save(entity));
        }

        return new DiscoveryOutcome(
                searchProvider.id(),
                rawResults.size(),
                registered.size(),
                duplicatesSkipped,
                policyRejected,
                registered
        );
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            return "{}";
        }
    }

    public record DiscoveryOutcome(
            String providerId,
            int rawCount,
            int registeredCount,
            int duplicatesSkipped,
            int policyRejected,
            List<SourceEntity> sources) {
    }
}
