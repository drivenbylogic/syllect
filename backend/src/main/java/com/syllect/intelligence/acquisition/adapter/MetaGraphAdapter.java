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
 * Optional Meta Graph API adapter for Facebook Pages / Places when {@code META_ACCESS_TOKEN} is configured.
 */
@Component
public class MetaGraphAdapter implements ProspectAdapter {

    private static final Logger log = LoggerFactory.getLogger(MetaGraphAdapter.class);

    private final String accessToken;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public MetaGraphAdapter(
            @Value("${syllect.adapters.meta.access-token:${META_ACCESS_TOKEN:}}") String accessToken,
            ObjectMapper objectMapper) {
        this.accessToken = accessToken != null ? accessToken.trim() : "";
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    }

    @Override
    public DiscoveryAdapterType type() {
        return DiscoveryAdapterType.META_GRAPH;
    }

    @Override
    public boolean isConfigured() {
        return !accessToken.isBlank();
    }

    @Override
    public String requiredCredentialHint() {
        return "META_ACCESS_TOKEN";
    }

    @Override
    public List<ProspectCandidate> discoverProspects(String query, boolean requireNoWebsite, int limit) {
        if (!isConfigured()) {
            return List.of();
        }
        int bounded = Math.max(1, Math.min(limit, 10));
        try {
            String encodedQuery = URLEncoder.encode(query, StandardCharsets.UTF_8);
            String url = "https://graph.facebook.com/v21.0/pages/search?q=" + encodedQuery
                    + "&fields=name,phone,emails,website,single_line_address,link&limit=" + bounded
                    + "&access_token=" + URLEncoder.encode(accessToken, StandardCharsets.UTF_8);

            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(15))
                    .GET()
                    .build();

            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                log.warn("Meta Graph API returned HTTP {}", resp.statusCode());
                return List.of();
            }

            JsonNode data = objectMapper.readTree(resp.body()).path("data");
            List<ProspectCandidate> out = new ArrayList<>();
            if (data.isArray()) {
                for (JsonNode page : data) {
                    String name = page.path("name").asText("");
                    String phone = page.path("phone").asText("");
                    String website = page.path("website").asText("");
                    String link = page.path("link").asText("");
                    String address = page.path("single_line_address").asText("");
                    String email = page.path("emails").isArray() && !page.path("emails").isEmpty()
                            ? page.path("emails").get(0).asText("")
                            : "";

                    boolean noSite = website.isBlank();
                    if (requireNoWebsite && !noSite) {
                        continue;
                    }
                    String targetUrl = !link.isBlank() ? link : website;
                    String snippet = name
                            + (address.isBlank() ? "" : " | Address: " + address)
                            + (phone.isBlank() ? "" : " | Phone: " + phone)
                            + (noSite ? " | No website listed on Facebook Page" : "");
                    out.add(new ProspectCandidate(
                            name, targetUrl, "facebook.com", phone, email, address, website, snippet, "meta_graph", noSite));
                }
            }
            return out;
        } catch (Exception ex) {
            log.warn("Meta Graph API call failed: {}", ex.getMessage());
            return List.of();
        }
    }
}
