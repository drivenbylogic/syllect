package com.syllect.intelligence.acquisition.adapter;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Discovers local business prospects via official Google Places API (New) when {@code GOOGLE_PLACES_API_KEY}
 * is configured, or automatically falls back to Serper's {@code /places} endpoint when {@code SERPER_API_KEY} is set.
 */
@Component
public class GooglePlacesAdapter implements ProspectAdapter {

    private static final Logger log = LoggerFactory.getLogger(GooglePlacesAdapter.class);
    private static final Set<String> SOCIAL_ONLY_DOMAINS = Set.of(
            "instagram.com", "facebook.com", "fb.com", "wa.me", "linktr.ee", "business.site", "justdial.com"
    );

    private final String googlePlacesApiKey;
    private final String serperApiKey;
    private final String serperBaseUrl;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public GooglePlacesAdapter(
            @Value("${syllect.adapters.google-places.api-key:${GOOGLE_PLACES_API_KEY:}}") String googlePlacesApiKey,
            @Value("${syllect.search.serper.api-key:${SERPER_API_KEY:}}") String serperApiKey,
            @Value("${syllect.search.serper.base-url:https://google.serper.dev}") String serperBaseUrl,
            ObjectMapper objectMapper) {
        this.googlePlacesApiKey = googlePlacesApiKey != null ? googlePlacesApiKey.trim() : "";
        this.serperApiKey = serperApiKey != null ? serperApiKey.trim() : "";
        this.serperBaseUrl = serperBaseUrl.endsWith("/")
                ? serperBaseUrl.substring(0, serperBaseUrl.length() - 1)
                : serperBaseUrl;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    }

    @Override
    public DiscoveryAdapterType type() {
        return DiscoveryAdapterType.GOOGLE_PLACES;
    }

    @Override
    public boolean isConfigured() {
        return !googlePlacesApiKey.isBlank() || !serperApiKey.isBlank();
    }

    @Override
    public String requiredCredentialHint() {
        return "GOOGLE_PLACES_API_KEY (or SERPER_API_KEY for Serper /places fallback)";
    }

    @Override
    public List<ProspectCandidate> discoverProspects(String query, boolean requireNoWebsite, int limit) {
        if (!isConfigured()) {
            return List.of();
        }
        int bounded = Math.max(1, Math.min(limit, 20));
        if (!googlePlacesApiKey.isBlank()) {
            return queryOfficialGooglePlaces(query, requireNoWebsite, bounded);
        }
        return querySerperPlaces(query, requireNoWebsite, bounded);
    }

    private List<ProspectCandidate> queryOfficialGooglePlaces(String query, boolean requireNoWebsite, int limit) {
        try {
            String body = objectMapper.writeValueAsString(Map.of(
                    "textQuery", query,
                    "maxResultCount", limit
            ));
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create("https://places.googleapis.com/v1/places:searchText"))
                    .timeout(Duration.ofSeconds(15))
                    .header("X-Goog-Api-Key", googlePlacesApiKey)
                    .header("X-Goog-FieldMask",
                            "places.displayName,places.formattedAddress,places.nationalPhoneNumber,"
                                    + "places.internationalPhoneNumber,places.websiteUri,places.googleMapsUri,places.primaryType")
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();

            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                log.warn("Google Places API returned HTTP {}: {}", resp.statusCode(), resp.body());
                return List.of();
            }

            JsonNode places = objectMapper.readTree(resp.body()).path("places");
            List<ProspectCandidate> out = new ArrayList<>();
            if (places.isArray()) {
                for (JsonNode p : places) {
                    String name = p.path("displayName").path("text").asText("");
                    String address = p.path("formattedAddress").asText("");
                    String phone = p.path("internationalPhoneNumber").asText("");
                    if (phone.isBlank()) {
                        phone = p.path("nationalPhoneNumber").asText("");
                    }
                    String website = p.path("websiteUri").asText("");
                    String mapsUrl = p.path("googleMapsUri").asText("");
                    String category = p.path("primaryType").asText("");

                    boolean noSite = isMissingOrSocialOnlyWebsite(website);
                    if (requireNoWebsite && !noSite) {
                        continue;
                    }
                    String targetUrl = !mapsUrl.isBlank() ? mapsUrl : (!website.isBlank() ? website : "https://maps.google.com/?q=" + name.replace(" ", "+"));
                    String domain = extractDomain(website.isBlank() ? targetUrl : website);
                    String snippet = buildSnippet(name, category, address, phone, website, noSite);
                    out.add(new ProspectCandidate(
                            name, targetUrl, domain, phone, null, address, website, snippet, "google_places", noSite));
                }
            }
            return out;
        } catch (Exception ex) {
            log.warn("Google Places API call failed: {}", ex.getMessage());
            return List.of();
        }
    }

    private List<ProspectCandidate> querySerperPlaces(String query, boolean requireNoWebsite, int limit) {
        try {
            String body = objectMapper.writeValueAsString(Map.of(
                    "q", query,
                    "num", limit
            ));
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(serperBaseUrl + "/places"))
                    .timeout(Duration.ofSeconds(15))
                    .header("X-API-KEY", serperApiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();

            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                log.warn("Serper /places returned HTTP {}", resp.statusCode());
                return List.of();
            }

            JsonNode places = objectMapper.readTree(resp.body()).path("places");
            List<ProspectCandidate> out = new ArrayList<>();
            if (places.isArray()) {
                for (JsonNode p : places) {
                    String name = p.path("title").asText("");
                    String address = p.path("address").asText("");
                    String phone = p.path("phoneNumber").asText("");
                    String website = p.path("website").asText("");
                    String category = p.path("category").asText("");
                    String cid = p.path("cid").asText("");

                    boolean noSite = isMissingOrSocialOnlyWebsite(website);
                    if (requireNoWebsite && !noSite) {
                        continue;
                    }
                    String targetUrl = !website.isBlank()
                            ? website
                            : (!cid.isBlank() ? "https://maps.google.com/?cid=" + cid : "https://maps.google.com/?q=" + name.replace(" ", "+"));
                    String domain = extractDomain(targetUrl);
                    String snippet = buildSnippet(name, category, address, phone, website, noSite);
                    out.add(new ProspectCandidate(
                            name, targetUrl, domain, phone, null, address, website, snippet, "serper_places", noSite));
                }
            }
            return out;
        } catch (Exception ex) {
            log.warn("Serper /places call failed: {}", ex.getMessage());
            return List.of();
        }
    }

    private boolean isMissingOrSocialOnlyWebsite(String website) {
        if (website == null || website.isBlank()) {
            return true;
        }
        String lower = website.toLowerCase(Locale.ROOT);
        for (String social : SOCIAL_ONLY_DOMAINS) {
            if (lower.contains(social)) {
                return true;
            }
        }
        return false;
    }

    private String extractDomain(String url) {
        try {
            String host = URI.create(url).getHost();
            return host != null ? host.toLowerCase(Locale.ROOT) : "maps.google.com";
        } catch (Exception ex) {
            return "maps.google.com";
        }
    }

    private String buildSnippet(
            String name, String category, String address, String phone, String website, boolean noSite) {
        return name
                + (category.isBlank() ? "" : " (" + category + ")")
                + (address.isBlank() ? "" : " | Address: " + address)
                + (phone.isBlank() ? "" : " | Phone: " + phone)
                + (noSite ? " | No dedicated website listed" : " | Website: " + website);
    }
}
