package com.syllect.intelligence.acquisition.browser;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType.LaunchOptions;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.Response;
import com.syllect.intelligence.acquisition.http.AcquisitionProperties;
import com.syllect.intelligence.acquisition.http.DomainThrottleService;
import com.syllect.intelligence.acquisition.http.DomainThrottleService.Permit;
import com.syllect.intelligence.acquisition.http.UrlPolicyException;
import com.syllect.intelligence.acquisition.http.UrlPolicyValidator;
import com.syllect.intelligence.acquisition.http.UrlPolicyValidator.ValidatedUrl;
import com.syllect.intelligence.platform.capability.CapabilityExecutionException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Explicit Playwright Java browser fallback for pages that require JS rendering.
 * Enforces {@link UrlPolicyValidator} on both the target URL and sub-requests; implements no stealth or anti-bot bypass.
 */
@Service
public class PlaywrightBrowserAcquisitionClient implements BrowserAcquisitionClient {

    private final AcquisitionProperties properties;
    private final UrlPolicyValidator urlPolicyValidator;
    private final DomainThrottleService domainThrottleService;

    public PlaywrightBrowserAcquisitionClient(
            AcquisitionProperties properties,
            UrlPolicyValidator urlPolicyValidator,
            DomainThrottleService domainThrottleService) {
        this.properties = properties;
        this.urlPolicyValidator = urlPolicyValidator;
        this.domainThrottleService = domainThrottleService;
    }

    @Override
    public BrowserFetchResult fetch(UUID workflowRunId, String url) {
        ValidatedUrl validated = urlPolicyValidator.validate(url);

        try (Permit ignored = domainThrottleService.acquire(workflowRunId, validated.host());
             Playwright playwright = Playwright.create();
             Browser browser = playwright.chromium().launch(new LaunchOptions().setHeadless(true));
             BrowserContext context = browser.newContext(
                     new Browser.NewContextOptions().setUserAgent(properties.getUserAgent()))) {

            Page page = context.newPage();
            page.route("**/*", route -> {
                String reqUrl = route.request().url();
                try {
                    urlPolicyValidator.validate(reqUrl);
                    route.resume();
                } catch (UrlPolicyException ex) {
                    route.abort("blockedbyclient");
                }
            });

            Response response = page.navigate(
                    validated.uri().toString(),
                    new Page.NavigateOptions().setTimeout(properties.getRequestTimeoutMs())
            );

            int status = response != null ? response.status() : 200;
            String finalUrl = page.url();
            urlPolicyValidator.validate(finalUrl);
            String html = page.content();
            byte[] bytes = html.getBytes(StandardCharsets.UTF_8);
            if (bytes.length > properties.getMaxResponseBytes()) {
                throw new CapabilityExecutionException(
                        "Rendered browser content exceeded maxResponseBytes (" + properties.getMaxResponseBytes() + ")",
                        false);
            }

            return new BrowserFetchResult(finalUrl, status, html, sha256Hex(bytes));
        } catch (CapabilityExecutionException | UrlPolicyException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new CapabilityExecutionException(
                    "Browser acquisition failed (Playwright may not be installed in this environment): "
                            + ex.getMessage(),
                    false,
                    ex);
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
