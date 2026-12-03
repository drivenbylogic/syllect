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
import java.util.Locale;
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

    private static final List<String> AGENCY_VENDOR_NOISE_TERMS = List.of(
            "web design", "website design", "website development", "web development",
            "website builder", "website templates", "build a website", "create a website",
            "digital marketing agency", "seo agency", "marketing agency", "advertising agency",
            "wordpress theme", "wix.com", "squarespace", "webflow", "shopify", "behance.net",
            "dribbble.com", "themeforest", "fiverr.com", "upwork.com", "clutch.co"
    );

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

            if (isVendorOrAgencyNoise(query, item, normalizedUrl)) {
                policyRejected++;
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

    private boolean isVendorOrAgencyNoise(String query, SearchResult item, String normalizedUrl) {
        String q = query != null ? query.toLowerCase(Locale.ROOT) : "";
        if (q.contains("web design") || q.contains("web development") || q.contains("marketing agency")
                || q.contains("software vendor") || q.contains("saas")) {
            return false;
        }
        String combined = (normalizedUrl + " "
                + (item.title() != null ? item.title() : "") + " "
                + (item.snippet() != null ? item.snippet() : "")).toLowerCase(Locale.ROOT);
        for (String term : AGENCY_VENDOR_NOISE_TERMS) {
            if (combined.contains(term)) {
                return true;
            }
        }
        return false;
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
