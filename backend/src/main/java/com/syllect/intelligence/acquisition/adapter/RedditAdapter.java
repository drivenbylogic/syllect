package com.syllect.intelligence.acquisition.adapter;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Searches public Reddit discussions via Reddit's public JSON search feed for intent-driven leads.
 */
@Component
public class RedditAdapter implements ProspectAdapter {

    private static final Logger log = LoggerFactory.getLogger(RedditAdapter.class);

    private final String userAgent;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public RedditAdapter(
            @Value("${syllect.adapters.reddit.user-agent:${REDDIT_USER_AGENT:SyllectBot/0.1 (public-research)}}") String userAgent,
            ObjectMapper objectMapper) {
        this.userAgent = userAgent;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    }

    @Override
    public DiscoveryAdapterType type() {
        return DiscoveryAdapterType.REDDIT;
    }

    @Override
    public boolean isConfigured() {
        return true;
    }

    @Override
    public String requiredCredentialHint() {
        return "None (uses public Reddit search feed; optional REDDIT_USER_AGENT)";
    }

    @Override
    public List<ProspectCandidate> discoverProspects(String query, boolean requireNoWebsite, int limit) {
        int bounded = Math.max(1, Math.min(limit, 10));
        try {
            String encoded = URLEncoder.encode(query, StandardCharsets.UTF_8);
            String url = "https://www.reddit.com/search.json?q=" + encoded + "&limit=" + bounded + "&sort=relevance";

            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(15))
                    .header("User-Agent", userAgent)
                    .GET()
                    .build();

            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                log.warn("Reddit search returned HTTP {}", resp.statusCode());
                return List.of();
            }

            JsonNode children = objectMapper.readTree(resp.body()).path("data").path("children");
            List<ProspectCandidate> out = new ArrayList<>();
            if (children.isArray()) {
                for (JsonNode child : children) {
                    JsonNode post = child.path("data");
                    String title = post.path("title").asText("");
                    String subreddit = post.path("subreddit_name_prefixed").asText("");
                    String permalink = post.path("permalink").asText("");
                    String selftext = post.path("selftext").asText("");
                    String postUrl = permalink.isBlank() ? "" : "https://www.reddit.com" + permalink;
                    if (postUrl.isBlank()) {
                        continue;
                    }
                    String snippet = (subreddit.isBlank() ? "" : "[" + subreddit + "] ")
                            + (selftext.length() > 280 ? selftext.substring(0, 280) : selftext);
                    out.add(new ProspectCandidate(
                            title, postUrl, "reddit.com", null, null, null, null, snippet, "reddit", false));
                }
            }
            return out;
        } catch (Exception ex) {
            log.warn("Reddit search failed: {}", ex.getMessage());
            return List.of();
        }
    }
}
