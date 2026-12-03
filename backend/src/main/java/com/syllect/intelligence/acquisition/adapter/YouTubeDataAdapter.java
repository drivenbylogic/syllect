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
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Discovers local business channels and contact descriptions via YouTube Data API v3.
 */
@Component
public class YouTubeDataAdapter implements ProspectAdapter {

    private static final Logger log = LoggerFactory.getLogger(YouTubeDataAdapter.class);
    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("\\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}\\b");
    private static final Pattern PHONE_PATTERN =
            Pattern.compile("(?:\\+91[\\s-]?)?[6-9]\\d{9}\\b|\\b0\\d{2,4}[\\s-]?\\d{6,8}\\b");

    private final String apiKey;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public YouTubeDataAdapter(
            @Value("${syllect.adapters.youtube.api-key:${YOUTUBE_API_KEY:}}") String apiKey,
            ObjectMapper objectMapper) {
        this.apiKey = apiKey != null ? apiKey.trim() : "";
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    }

    @Override
    public DiscoveryAdapterType type() {
        return DiscoveryAdapterType.YOUTUBE;
    }

    @Override
    public boolean isConfigured() {
        return !apiKey.isBlank();
    }

    @Override
    public String requiredCredentialHint() {
        return "YOUTUBE_API_KEY";
    }

    @Override
    public List<ProspectCandidate> discoverProspects(String query, boolean requireNoWebsite, int limit) {
        if (!isConfigured()) {
            return List.of();
        }
        int bounded = Math.max(1, Math.min(limit, 10));
        try {
            String encoded = URLEncoder.encode(query, StandardCharsets.UTF_8);
            String url = "https://www.googleapis.com/youtube/v3/search?part=snippet&type=channel,video&maxResults="
                    + bounded + "&q=" + encoded + "&key=" + URLEncoder.encode(apiKey, StandardCharsets.UTF_8);

            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(15))
                    .GET()
                    .build();

            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                log.warn("YouTube Data API returned HTTP {}", resp.statusCode());
                return List.of();
            }

            JsonNode items = objectMapper.readTree(resp.body()).path("items");
            List<ProspectCandidate> out = new ArrayList<>();
            if (items.isArray()) {
                for (JsonNode item : items) {
                    JsonNode snippet = item.path("snippet");
                    String title = snippet.path("channelTitle").asText(snippet.path("title").asText(""));
                    String description = snippet.path("description").asText("");
                    String channelId = snippet.path("channelId").asText("");
                    String videoId = item.path("id").path("videoId").asText("");
                    String targetUrl = !channelId.isBlank()
                            ? "https://www.youtube.com/channel/" + channelId
                            : "https://www.youtube.com/watch?v=" + videoId;

                    String combined = title + " " + description;
                    String phone = firstMatch(PHONE_PATTERN, combined);
                    String email = firstMatch(EMAIL_PATTERN, combined);

                    out.add(new ProspectCandidate(
                            title, targetUrl, "youtube.com", phone, email, null, null, description, "youtube", false));
                }
            }
            return out;
        } catch (Exception ex) {
            log.warn("YouTube Data API call failed: {}", ex.getMessage());
            return List.of();
        }
    }

    private String firstMatch(Pattern pattern, String text) {
        Matcher m = pattern.matcher(text);
        return m.find() ? m.group().trim() : null;
    }
}
