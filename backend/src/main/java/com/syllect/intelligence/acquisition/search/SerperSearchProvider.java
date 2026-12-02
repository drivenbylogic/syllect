package com.syllect.intelligence.acquisition.search;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.syllect.intelligence.platform.capability.CapabilityExecutionException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Search provider adapter for Serper (Google Search API), configurable via {@code SERPER_API_KEY}.
 */
@Component
public class SerperSearchProvider implements SearchProvider {

    private final String apiKey;
    private final String baseUrl;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public SerperSearchProvider(
            @Value("${syllect.search.serper.api-key:${SERPER_API_KEY:}}") String apiKey,
            @Value("${syllect.search.serper.base-url:https://google.serper.dev}") String baseUrl,
            ObjectMapper objectMapper) {
        this.apiKey = apiKey;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    @Override
    public String id() {
        return "serper";
    }

    @Override
    public List<SearchResult> search(String query, int limit) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new CapabilityExecutionException(
                    "Serper search provider is not configured (missing SERPER_API_KEY)", false);
        }
        int boundedLimit = Math.max(1, Math.min(limit, 20));
        try {
            String requestBody = objectMapper.writeValueAsString(Map.of(
                    "q", query,
                    "num", boundedLimit
            ));
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/search"))
                    .timeout(Duration.ofSeconds(15))
                    .header("X-API-KEY", apiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 429 || response.statusCode() >= 500) {
                throw new CapabilityExecutionException(
                        "Search provider transient error: HTTP " + response.statusCode(), true);
            }
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new CapabilityExecutionException(
                        "Search provider rejected request: HTTP " + response.statusCode(), false);
            }

            JsonNode root = objectMapper.readTree(response.body());
            JsonNode organic = root.path("organic");
            List<SearchResult> results = new ArrayList<>();
            if (organic.isArray()) {
                int rank = 1;
                for (JsonNode item : organic) {
                    String link = item.path("link").asText("");
                    if (link.isBlank()) {
                        continue;
                    }
                    String domain = extractHost(link);
                    results.add(new SearchResult(
                            item.path("title").asText(""),
                            link,
                            item.path("snippet").asText(""),
                            domain,
                            item.hasNonNull("position") ? item.path("position").asInt(rank) : rank,
                            id()
                    ));
                    rank++;
                    if (results.size() >= boundedLimit) {
                        break;
                    }
                }
            }
            return results;
        } catch (CapabilityExecutionException ex) {
            throw ex;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new CapabilityExecutionException("Search request interrupted", false, ex);
        } catch (Exception ex) {
            throw new CapabilityExecutionException("Search request failed: " + ex.getMessage(), true, ex);
        }
    }

    private String extractHost(String url) {
        try {
            String host = URI.create(url).getHost();
            return host != null ? host.toLowerCase() : "";
        } catch (Exception e) {
            return "";
        }
    }
}
