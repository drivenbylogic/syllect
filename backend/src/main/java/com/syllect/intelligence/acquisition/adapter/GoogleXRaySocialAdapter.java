package com.syllect.intelligence.acquisition.adapter;

import com.syllect.intelligence.acquisition.search.SearchProvider;
import com.syllect.intelligence.acquisition.search.SearchResult;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Discovers public social media business profiles (Instagram & Facebook) using Google X-Ray Search
 * via {@link SearchProvider}, extracting contact signals directly from indexed snippets without
 * triggering social login walls.
 */
@Component
public class GoogleXRaySocialAdapter implements ProspectAdapter {

    private static final Logger log = LoggerFactory.getLogger(GoogleXRaySocialAdapter.class);
    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("\\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}\\b");
    private static final Pattern PHONE_PATTERN =
            Pattern.compile("(?:\\+91[\\s-]?)?[6-9]\\d{9}\\b|\\b0\\d{2,4}[\\s-]?\\d{6,8}\\b");

    private final SearchProvider searchProvider;
    private final String serperApiKey;

    public GoogleXRaySocialAdapter(
            SearchProvider searchProvider,
            @Value("${syllect.search.serper.api-key:${SERPER_API_KEY:}}") String serperApiKey) {
        this.searchProvider = searchProvider;
        this.serperApiKey = serperApiKey != null ? serperApiKey.trim() : "";
    }

    @Override
    public DiscoveryAdapterType type() {
        return DiscoveryAdapterType.SOCIAL_XRAY;
    }

    @Override
    public boolean isConfigured() {
        return !serperApiKey.isBlank();
    }

    @Override
    public String requiredCredentialHint() {
        return "SERPER_API_KEY";
    }

    @Override
    public List<ProspectCandidate> discoverProspects(String query, boolean requireNoWebsite, int limit) {
        if (!isConfigured()) {
            return List.of();
        }
        String xrayQuery = query.toLowerCase(Locale.ROOT).contains("site:")
                ? query
                : "(site:instagram.com OR site:facebook.com) " + query;

        try {
            List<SearchResult> results = searchProvider.search(xrayQuery, limit);
            List<ProspectCandidate> out = new ArrayList<>();
            for (SearchResult item : results) {
                String combined = (item.title() + " " + item.snippet()).trim();
                String phone = firstMatch(PHONE_PATTERN, combined);
                String email = firstMatch(EMAIL_PATTERN, combined);
                out.add(new ProspectCandidate(
                        item.title(),
                        item.url(),
                        item.domain(),
                        phone,
                        email,
                        null,
                        null,
                        item.snippet(),
                        "social_xray",
                        true
                ));
            }
            return out;
        } catch (Exception ex) {
            log.warn("Google X-Ray search failed: {}", ex.getMessage());
            return List.of();
        }
    }

    private String firstMatch(Pattern pattern, String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        Matcher m = pattern.matcher(text);
        return m.find() ? m.group().trim() : null;
    }
}
