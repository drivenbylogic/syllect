package com.syllect.intelligence.acquisition.http;

import com.syllect.intelligence.acquisition.http.DomainThrottleService.Permit;
import com.syllect.intelligence.acquisition.http.UrlPolicyValidator.ValidatedUrl;
import com.syllect.intelligence.platform.capability.CapabilityExecutionException;
import com.syllect.intelligence.platform.policy.GovernanceService;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Policy-controlled HTTP acquisition client using Java {@link HttpClient}.
 * Disables automatic redirects so every redirect hop is revalidated via {@link UrlPolicyValidator}.
 */
@Service
public class HttpAcquisitionClient {

    private final AcquisitionProperties properties;
    private final UrlPolicyValidator urlPolicyValidator;
    private final DomainThrottleService domainThrottleService;
    private final GovernanceService governanceService;
    private final HttpClient httpClient;

    public HttpAcquisitionClient(
            AcquisitionProperties properties,
            UrlPolicyValidator urlPolicyValidator,
            DomainThrottleService domainThrottleService,
            GovernanceService governanceService) {
        this.properties = properties;
        this.urlPolicyValidator = urlPolicyValidator;
        this.domainThrottleService = domainThrottleService;
        this.governanceService = governanceService;
        this.httpClient = HttpClient.newBuilder()
                .followRedirects(Redirect.NEVER)
                .connectTimeout(Duration.ofMillis(properties.getConnectTimeoutMs()))
                .build();
    }

    public HttpFetchResult fetch(UUID workflowRunId, String rawUrl) {
        governanceService.assertAcquisitionAllowed();
        ValidatedUrl current = urlPolicyValidator.validate(rawUrl);

        for (int hop = 0; hop <= properties.getMaxRedirects(); hop++) {
            HttpResponse<InputStream> response;
            try (Permit ignored = domainThrottleService.acquire(workflowRunId, current.host())) {
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(current.uri())
                        .timeout(Duration.ofMillis(properties.getRequestTimeoutMs()))
                        .header("User-Agent", properties.getUserAgent())
                        .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                        .GET()
                        .build();
                response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
            } catch (CapabilityExecutionException ex) {
                throw ex;
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new CapabilityExecutionException("HTTP fetch interrupted", false, ex);
            } catch (IOException ex) {
                throw new CapabilityExecutionException("HTTP fetch failed: " + ex.getMessage(), true, ex);
            }

            int status = response.statusCode();
            if (isRedirect(status)) {
                closeQuietly(response.body());
                Optional<String> location = response.headers().firstValue("Location");
                if (location.isEmpty() || location.get().isBlank()) {
                    throw new CapabilityExecutionException("Redirect response missing Location header", false);
                }
                if (hop == properties.getMaxRedirects()) {
                    throw new CapabilityExecutionException(
                            "Exceeded maximum redirects (" + properties.getMaxRedirects() + ")", false);
                }
                URI resolvedTarget = current.uri().resolve(location.get().trim());
                current = urlPolicyValidator.validate(resolvedTarget.toString());
                continue;
            }

            Optional<String> contentLength = response.headers().firstValue("Content-Length");
            if (contentLength.isPresent()) {
                try {
                    long declaredLength = Long.parseLong(contentLength.get().trim());
                    if (declaredLength > properties.getMaxResponseBytes()) {
                        closeQuietly(response.body());
                        throw new CapabilityExecutionException(
                                "Response exceeds maxResponseBytes (" + properties.getMaxResponseBytes() + ")", false);
                    }
                } catch (NumberFormatException ignored) {
                    // Fall back to bounded stream read below
                }
            }

            byte[] bytes = readBounded(response.body(), properties.getMaxResponseBytes());
            String contentType = response.headers().firstValue("Content-Type").orElse("application/octet-stream");
            String sha256 = sha256Hex(bytes);

            if (status == 429 || status >= 500) {
                throw new CapabilityExecutionException("Remote server returned HTTP " + status, true);
            }

            return new HttpFetchResult(current.uri().toString(), status, contentType, bytes, sha256);
        }

        throw new CapabilityExecutionException("Redirect loop aborted", false);
    }

    private boolean isRedirect(int status) {
        return status == 301 || status == 302 || status == 303 || status == 307 || status == 308;
    }

    private byte[] readBounded(InputStream in, int maxBytes) {
        try (in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int total = 0;
            int read;
            while ((read = in.read(buffer)) != -1) {
                total += read;
                if (total > maxBytes) {
                    throw new CapabilityExecutionException(
                            "Response body exceeded maxResponseBytes (" + maxBytes + ")", false);
                }
                out.write(buffer, 0, read);
            }
            return out.toByteArray();
        } catch (CapabilityExecutionException ex) {
            throw ex;
        } catch (IOException ex) {
            throw new CapabilityExecutionException("Failed reading HTTP response body: " + ex.getMessage(), true, ex);
        }
    }

    private void closeQuietly(InputStream in) {
        if (in != null) {
            try {
                in.close();
            } catch (IOException ignored) {
            }
        }
    }

    private String sha256Hex(byte[] bytes) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(bytes));
        } catch (Exception e) {
            return "";
        }
    }
}
