package com.syllect.intelligence.acquisition.http;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.syllect.intelligence.acquisition.browser.BrowserAcquisitionClient;
import com.syllect.intelligence.acquisition.browser.BrowserFetchResult;
import com.syllect.intelligence.acquisition.http.UrlPolicyValidator.ValidatedUrl;
import com.syllect.intelligence.infrastructure.persistence.SourceEntity;
import com.syllect.intelligence.infrastructure.persistence.SourceRepository;
import com.syllect.intelligence.platform.capability.CapabilityExecutionException;
import com.syllect.intelligence.platform.source.AcquisitionMethod;
import com.syllect.intelligence.platform.source.SourceStatus;
import com.syllect.intelligence.platform.source.SourceType;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Orchestrates policy-controlled acquisition: URL policy -> HTTP -> Jsoup parse -> optional browser fallback.
 */
@Service
public class AcquisitionService {

    private final UrlPolicyValidator urlPolicyValidator;
    private final HttpAcquisitionClient httpAcquisitionClient;
    private final HtmlParser htmlParser;
    private final BrowserAcquisitionClient browserAcquisitionClient;
    private final SourceRepository sourceRepository;
    private final ObjectMapper objectMapper;

    public AcquisitionService(
            UrlPolicyValidator urlPolicyValidator,
            HttpAcquisitionClient httpAcquisitionClient,
            HtmlParser htmlParser,
            BrowserAcquisitionClient browserAcquisitionClient,
            SourceRepository sourceRepository,
            ObjectMapper objectMapper) {
        this.urlPolicyValidator = urlPolicyValidator;
        this.httpAcquisitionClient = httpAcquisitionClient;
        this.htmlParser = htmlParser;
        this.browserAcquisitionClient = browserAcquisitionClient;
        this.sourceRepository = sourceRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional(noRollbackFor = CapabilityExecutionException.class)
    public SourceEntity acquireUrl(
            UUID ownerId,
            UUID workflowRunId,
            UUID researchRunId,
            String rawUrl,
            boolean allowBrowserFallback) {
        ValidatedUrl validated;
        try {
            validated = urlPolicyValidator.validate(rawUrl);
        } catch (UrlPolicyException ex) {
            SourceEntity blocked = new SourceEntity(
                    UUID.randomUUID(),
                    ownerId,
                    workflowRunId,
                    researchRunId,
                    rawUrl != null ? rawUrl : "",
                    "blocked",
                    SourceType.WEB_PAGE,
                    AcquisitionMethod.NONE,
                    SourceStatus.BLOCKED,
                    Instant.now()
            );
            blocked.setFailureReason(ex.getMessage());
            sourceRepository.save(blocked);
            throw new CapabilityExecutionException(ex.getMessage(), false, ex);
        }

        SourceEntity source = new SourceEntity(
                UUID.randomUUID(),
                ownerId,
                workflowRunId,
                researchRunId,
                validated.uri().toString(),
                validated.host(),
                SourceType.WEB_PAGE,
                AcquisitionMethod.HTTP,
                SourceStatus.DISCOVERED,
                Instant.now()
        );

        try {
            HttpFetchResult httpResult = httpAcquisitionClient.fetch(workflowRunId, validated.uri().toString());
            source.setHttpStatus(httpResult.statusCode());
            source.setContentType(httpResult.contentType());
            source.setContentHash(httpResult.contentHashSha256());
            source.setCanonicalUrl(httpResult.finalUrl());
            source.setRetrievedAt(Instant.now());

            if (httpResult.statusCode() >= 400) {
                source.setStatus(httpResult.statusCode() == 403 || httpResult.statusCode() == 401
                        ? SourceStatus.BLOCKED
                        : SourceStatus.FAILED);
                source.setFailureReason("HTTP " + httpResult.statusCode());
                return sourceRepository.save(source);
            }

            boolean isHtml = httpResult.contentType().toLowerCase().contains("html");
            if (isHtml) {
                HtmlParseResult parsed = htmlParser.parse(httpResult.body(), httpResult.finalUrl());
                if (allowBrowserFallback && parsed.needsBrowserRendering()) {
                    BrowserFetchResult browserResult =
                            browserAcquisitionClient.fetch(workflowRunId, httpResult.finalUrl());
                    source.setAcquisitionMethod(AcquisitionMethod.BROWSER);
                    source.setHttpStatus(browserResult.statusCode());
                    source.setContentHash(browserResult.contentHashSha256());
                    source.setCanonicalUrl(browserResult.finalUrl());
                    source.setRetrievedAt(Instant.now());
                    parsed = htmlParser.parse(
                            browserResult.htmlContent().getBytes(StandardCharsets.UTF_8),
                            browserResult.finalUrl()
                    );
                }
                applyHtmlParse(source, parsed);
            }

            source.setStatus(SourceStatus.ACQUIRED);
            return sourceRepository.save(source);
        } catch (UrlPolicyException ex) {
            source.setStatus(SourceStatus.BLOCKED);
            source.setFailureReason(ex.getMessage());
            sourceRepository.save(source);
            throw new CapabilityExecutionException(ex.getMessage(), false, ex);
        } catch (CapabilityExecutionException ex) {
            source.setStatus(SourceStatus.FAILED);
            source.setFailureReason(ex.getMessage());
            sourceRepository.save(source);
            throw ex;
        }
    }

    private void applyHtmlParse(SourceEntity source, HtmlParseResult parsed) {
        if (!parsed.title().isBlank()) {
            source.setTitle(parsed.title());
        }
        if (!parsed.canonicalUrl().isBlank()) {
            source.setCanonicalUrl(parsed.canonicalUrl());
        }
        source.setTextExcerpt(parsed.textExcerpt());
        Map<String, Object> meta = new LinkedHashMap<>(parsed.metadata());
        meta.put("linkCount", parsed.links().size());
        meta.put("links", parsed.links().stream().limit(20).toList());
        try {
            source.setMetadataJson(objectMapper.writeValueAsString(meta));
        } catch (Exception ignored) {
        }
    }
}
