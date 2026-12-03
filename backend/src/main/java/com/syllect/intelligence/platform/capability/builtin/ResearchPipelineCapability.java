package com.syllect.intelligence.platform.capability.builtin;

import com.syllect.intelligence.acquisition.adapter.DiscoveryAdapterType;
import com.syllect.intelligence.acquisition.adapter.ProspectAdapter;
import com.syllect.intelligence.acquisition.adapter.ProspectCandidate;
import com.syllect.intelligence.acquisition.document.DocumentProcessingService;
import com.syllect.intelligence.acquisition.search.DiscoveryService;
import com.syllect.intelligence.acquisition.search.DiscoveryService.DiscoveryOutcome;
import com.syllect.intelligence.application.ResearchRunStatus;
import com.syllect.intelligence.infrastructure.persistence.DocumentEntity;
import com.syllect.intelligence.infrastructure.persistence.EntityRecord;
import com.syllect.intelligence.infrastructure.persistence.EvidenceEntity;
import com.syllect.intelligence.infrastructure.persistence.QualificationResultEntity;
import com.syllect.intelligence.infrastructure.persistence.ResearchRunEntity;
import com.syllect.intelligence.infrastructure.persistence.ResearchRunRepository;
import com.syllect.intelligence.infrastructure.persistence.SourceEntity;
import com.syllect.intelligence.infrastructure.persistence.SourceRepository;
import com.syllect.intelligence.platform.ai.service.AdapterRouterService;
import com.syllect.intelligence.platform.ai.service.AdapterRouterService.RoutingDecision;
import com.syllect.intelligence.platform.ai.service.AiExtractionService;
import com.syllect.intelligence.platform.analysis.QualificationResultService;
import com.syllect.intelligence.platform.capability.CapabilityContext;
import com.syllect.intelligence.platform.capability.CapabilityDescriptor;
import com.syllect.intelligence.platform.capability.CapabilityExecutionException;
import com.syllect.intelligence.platform.capability.CapabilityField;
import com.syllect.intelligence.platform.capability.CapabilityField.FieldType;
import com.syllect.intelligence.platform.capability.CapabilityHandler;
import com.syllect.intelligence.platform.capability.CapabilityResult;
import com.syllect.intelligence.platform.entity.EntityService;
import com.syllect.intelligence.platform.evidence.ClaimService;
import com.syllect.intelligence.platform.evidence.EvidenceStance;
import com.syllect.intelligence.platform.evidence.ExtractionMethod;
import com.syllect.intelligence.platform.evidence.ProvenanceType;
import com.syllect.intelligence.platform.source.AcquisitionMethod;
import com.syllect.intelligence.platform.source.DocumentStatus;
import com.syllect.intelligence.platform.source.SourceStatus;
import com.syllect.intelligence.platform.source.SourceType;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * Executes an objective-aware end-to-end research pipeline for a ResearchRun:
 * AI Adapter Routing -> Selected Adapters (Google Places, Social X-Ray, YouTube, Reddit, Meta Graph, or Web Search) ->
 * Entity Resolution -> Grounded Claim Extraction -> Qualification Results.
 */
@Component
public class ResearchPipelineCapability implements CapabilityHandler {

    private static final Logger log = LoggerFactory.getLogger(ResearchPipelineCapability.class);
    private static final int DEFAULT_MAX_SOURCES = 5;

    private static final CapabilityDescriptor DESCRIPTOR = new CapabilityDescriptor(
            "research.pipeline",
            "1.1.0",
            "Routes by objective to Google Places, Social X-Ray, YouTube, Reddit, Meta Graph, or Web Search, then resolves entities and qualifies results.",
            List.of(
                    new CapabilityField("researchRunId", FieldType.STRING, true, "Research run UUID"),
                    new CapabilityField("objective", FieldType.STRING, true, "Research objective"),
                    new CapabilityField("outcomeProfile", FieldType.STRING, true, "Outcome profile ID"),
                    new CapabilityField("maxSources", FieldType.INTEGER, false, "Maximum prospects/sources to process (default 5)")
            ),
            List.of(
                    new CapabilityField("adaptersSelected", FieldType.ARRAY, true, "Adapters chosen by AI router"),
                    new CapabilityField("sourcesDiscovered", FieldType.INTEGER, true, "Number of discovered sources"),
                    new CapabilityField("documentsProcessed", FieldType.INTEGER, true, "Number of processed documents"),
                    new CapabilityField("entitiesResolved", FieldType.INTEGER, true, "Number of resolved entities"),
                    new CapabilityField("resultsQualified", FieldType.INTEGER, true, "Number of qualified results")
            ),
            180,
            0
    );

    private final ResearchRunRepository researchRunRepository;
    private final SourceRepository sourceRepository;
    private final AdapterRouterService adapterRouterService;
    private final Map<DiscoveryAdapterType, ProspectAdapter> prospectAdapters;
    private final DiscoveryService discoveryService;
    private final DocumentProcessingService documentProcessingService;
    private final EntityService entityService;
    private final AiExtractionService aiExtractionService;
    private final ClaimService claimService;
    private final ObjectProvider<QualificationResultService> qualificationResultServiceProvider;

    public ResearchPipelineCapability(
            ResearchRunRepository researchRunRepository,
            SourceRepository sourceRepository,
            AdapterRouterService adapterRouterService,
            List<ProspectAdapter> adapterList,
            DiscoveryService discoveryService,
            DocumentProcessingService documentProcessingService,
            EntityService entityService,
            AiExtractionService aiExtractionService,
            ClaimService claimService,
            ObjectProvider<QualificationResultService> qualificationResultServiceProvider) {
        this.researchRunRepository = researchRunRepository;
        this.sourceRepository = sourceRepository;
        this.adapterRouterService = adapterRouterService;
        this.prospectAdapters = new EnumMap<>(DiscoveryAdapterType.class);
        for (ProspectAdapter adapter : adapterList) {
            this.prospectAdapters.put(adapter.type(), adapter);
        }
        this.discoveryService = discoveryService;
        this.documentProcessingService = documentProcessingService;
        this.entityService = entityService;
        this.aiExtractionService = aiExtractionService;
        this.claimService = claimService;
        this.qualificationResultServiceProvider = qualificationResultServiceProvider;
    }

    @Override
    public CapabilityDescriptor descriptor() {
        return DESCRIPTOR;
    }

    @Override
    public CapabilityResult execute(Map<String, Object> params, CapabilityContext context) {
        UUID researchRunId = UUID.fromString(String.valueOf(params.get("researchRunId")));
        String objective = String.valueOf(params.get("objective"));
        String outcomeProfile = String.valueOf(params.get("outcomeProfile"));
        int maxSources = params.get("maxSources") instanceof Number n
                ? Math.max(1, Math.min(n.intValue(), 10))
                : DEFAULT_MAX_SOURCES;

        ResearchRunEntity run = researchRunRepository.findById(researchRunId)
                .orElseThrow(() -> new CapabilityExecutionException("Research run not found: " + researchRunId, false));

        UUID ownerId = run.getOwnerId();
        UUID workflowRunId = context.getWorkflowRunId();

        try {
            RoutingDecision routing = adapterRouterService.route(ownerId, workflowRunId, objective, outcomeProfile);
            List<String> queries = routing.searchQueries();

            int sourcesDiscovered = 0;
            int docsProcessed = 0;
            int entitiesResolved = 0;
            int resultsQualified = 0;
            List<String> sourceErrors = new ArrayList<>();
            List<String> skippedAdapters = new ArrayList<>();
            List<String> resultIds = new ArrayList<>();
            Set<String> seenUrls = new LinkedHashSet<>();

            for (DiscoveryAdapterType adapterType : routing.adapters()) {
                if (adapterType == DiscoveryAdapterType.WEB_SEARCH) {
                    List<SourceEntity> webDiscovered = new ArrayList<>();
                    for (String query : queries) {
                        DiscoveryOutcome outcome = discoveryService.discover(
                                ownerId, workflowRunId, researchRunId, query, 5);
                        for (SourceEntity src : outcome.sources()) {
                            if (seenUrls.add(src.getUrl())) {
                                webDiscovered.add(src);
                                sourcesDiscovered++;
                            }
                        }
                    }
                    int limit = Math.min(maxSources, webDiscovered.size());
                    for (int i = 0; i < limit; i++) {
                        SourceEntity source = webDiscovered.get(i);
                        try {
                            SourceProcessingSummary summary = processSourceEndToEnd(
                                    ownerId, workflowRunId, researchRunId, outcomeProfile, source);
                            if (summary != null) {
                                docsProcessed++;
                                entitiesResolved++;
                                resultsQualified++;
                                resultIds.add(summary.resultId().toString());
                            }
                        } catch (Exception ex) {
                            log.warn("Pipeline skipped source {} ({}): {}", source.getId(), source.getUrl(), ex.getMessage());
                            source.setStatus(SourceStatus.FAILED);
                            source.setFailureReason(ex.getMessage());
                            sourceRepository.save(source);
                            sourceErrors.add(source.getDomain() + ": " + ex.getMessage());
                        }
                    }
                    continue;
                }

                ProspectAdapter adapter = prospectAdapters.get(adapterType);
                if (adapter == null) {
                    continue;
                }
                if (!adapter.isConfigured()) {
                    skippedAdapters.add(adapterType.name() + " (requires " + adapter.requiredCredentialHint() + ")");
                    continue;
                }

                List<ProspectCandidate> candidates = new ArrayList<>();
                for (String query : queries) {
                    for (ProspectCandidate c : adapter.discoverProspects(query, routing.requireNoWebsite(), 5)) {
                        if (c.url() != null && seenUrls.add(c.url())) {
                            candidates.add(c);
                            sourcesDiscovered++;
                        }
                    }
                }

                int limit = Math.min(maxSources, candidates.size());
                for (int i = 0; i < limit; i++) {
                    ProspectCandidate candidate = candidates.get(i);
                    try {
                        UUID resultId = persistCandidateProspect(
                                ownerId, workflowRunId, researchRunId, outcomeProfile, candidate);
                        entitiesResolved++;
                        resultsQualified++;
                        resultIds.add(resultId.toString());
                    } catch (Exception ex) {
                        log.warn("Failed persisting candidate {}: {}", candidate.name(), ex.getMessage());
                        sourceErrors.add(candidate.name() + ": " + ex.getMessage());
                    }
                }
            }

            updateRunStatus(researchRunId, ResearchRunStatus.COMPLETED);

            Map<String, Object> output = new LinkedHashMap<>();
            output.put("adaptersSelected", routing.adapters().stream().map(Enum::name).toList());
            output.put("requireNoWebsite", routing.requireNoWebsite());
            output.put("routingRationale", routing.rationale());
            output.put("queries", queries);
            output.put("sourcesDiscovered", sourcesDiscovered);
            output.put("documentsProcessed", docsProcessed);
            output.put("entitiesResolved", entitiesResolved);
            output.put("resultsQualified", resultsQualified);
            output.put("resultIds", resultIds);
            if (!skippedAdapters.isEmpty()) {
                output.put("skippedAdapters", skippedAdapters);
            }
            if (!sourceErrors.isEmpty()) {
                output.put("sourceErrors", sourceErrors);
            }
            return new CapabilityResult(output);
        } catch (Exception ex) {
            updateRunStatus(researchRunId, ResearchRunStatus.FAILED);
            if (ex instanceof CapabilityExecutionException cee) {
                throw cee;
            }
            throw new CapabilityExecutionException("Research pipeline failed: " + ex.getMessage(), false, ex);
        }
    }

    public SourceProcessingSummary processSourceEndToEnd(
            UUID ownerId,
            UUID workflowRunId,
            UUID researchRunId,
            String outcomeProfile,
            SourceEntity source) {
        DocumentEntity doc = documentProcessingService.fetchAndProcessSource(
                ownerId, workflowRunId, source.getId());
        if (doc.getStatus() != DocumentStatus.PROCESSED) {
            return null;
        }
        String orgName = deriveOrganizationName(source, doc);
        EntityRecord entity = entityService.createEntity(
                ownerId, orgName, source.getDomain(), null, List.of(), Map.of(), source.getId());
        aiExtractionService.extractClaimsFromDocument(ownerId, doc.getId(), entity.getId());
        QualificationResultEntity result = qualificationResultServiceProvider.getObject().qualifyEntity(
                ownerId,
                entity.getId(),
                outcomeProfile != null && !outcomeProfile.isBlank() ? outcomeProfile : "commercial-prospecting",
                researchRunId,
                workflowRunId,
                null,
                false);
        return new SourceProcessingSummary(doc.getId(), entity.getId(), result.getId());
    }

    private UUID persistCandidateProspect(
            UUID ownerId,
            UUID workflowRunId,
            UUID researchRunId,
            String outcomeProfile,
            ProspectCandidate candidate) {
        Instant now = Instant.now();
        SourceEntity source = new SourceEntity(
                UUID.randomUUID(),
                ownerId,
                workflowRunId,
                researchRunId,
                candidate.url(),
                candidate.domain() != null ? candidate.domain() : "unknown",
                SourceType.SEARCH_RESULT,
                AcquisitionMethod.HTTP,
                SourceStatus.ACQUIRED,
                now
        );
        source.setTitle(candidate.name());
        source.setTextExcerpt(candidate.snippet());
        source.setRetrievedAt(now);
        sourceRepository.save(source);

        String orgName = candidate.name() != null && !candidate.name().isBlank()
                ? candidate.name().trim()
                : source.getDomain();
        EntityRecord entity = entityService.createEntity(
                ownerId, orgName, candidate.domain(), candidate.address(), List.of(), Map.of(), source.getId());

        String excerpt = (candidate.snippet() != null && !candidate.snippet().isBlank())
                ? candidate.snippet()
                : orgName;

        addDeterministicClaim(ownerId, entity.getId(), source.getId(), candidate.adapterId(),
                "contact_route", candidate.url(), excerpt, now);
        if (candidate.phone() != null && !candidate.phone().isBlank()) {
            addDeterministicClaim(ownerId, entity.getId(), source.getId(), candidate.adapterId(),
                    "phone", candidate.phone(), excerpt, now);
        }
        if (candidate.email() != null && !candidate.email().isBlank()) {
            addDeterministicClaim(ownerId, entity.getId(), source.getId(), candidate.adapterId(),
                    "business_email", candidate.email(), excerpt, now);
        }
        if (candidate.address() != null && !candidate.address().isBlank()) {
            addDeterministicClaim(ownerId, entity.getId(), source.getId(), candidate.adapterId(),
                    "geography", candidate.address(), excerpt, now);
        }
        addDeterministicClaim(ownerId, entity.getId(), source.getId(), candidate.adapterId(),
                "digital_signal",
                candidate.noWebsiteSignal() ? "No dedicated website listed" : "Website: " + candidate.websiteUrl(),
                excerpt,
                now);

        QualificationResultEntity result = qualificationResultServiceProvider.getObject().qualifyEntity(
                ownerId,
                entity.getId(),
                outcomeProfile != null && !outcomeProfile.isBlank() ? outcomeProfile : "commercial-prospecting",
                researchRunId,
                workflowRunId,
                null,
                false);
        return result.getId();
    }

    private void addDeterministicClaim(
            UUID ownerId,
            UUID entityId,
            UUID sourceId,
            String locator,
            String predicate,
            String value,
            String excerpt,
            Instant retrievedAt) {
        EvidenceEntity ev = claimService.createEvidence(
                ownerId,
                sourceId,
                null,
                null,
                locator,
                excerpt,
                ExtractionMethod.DETERMINISTIC,
                retrievedAt
        );
        claimService.createClaim(
                ownerId,
                entityId,
                predicate,
                value,
                ProvenanceType.SOURCE_BACKED,
                retrievedAt,
                null,
                List.of(ev.getId()),
                EvidenceStance.SUPPORTING
        );
    }

    public record SourceProcessingSummary(UUID documentId, UUID entityId, UUID resultId) {
    }

    private void updateRunStatus(UUID researchRunId, ResearchRunStatus status) {
        researchRunRepository.findById(researchRunId).ifPresent(entity -> {
            entity.setStatus(status);
            researchRunRepository.save(entity);
        });
    }

    private String deriveOrganizationName(SourceEntity source, DocumentEntity doc) {
        String raw = (source.getTitle() != null && !source.getTitle().isBlank())
                ? source.getTitle()
                : (doc.getTitle() != null && !doc.getTitle().isBlank() ? doc.getTitle() : source.getDomain());
        String cleaned = raw.trim();
        for (String sep : List.of(" | ", " - ", " :: ", " · ")) {
            int idx = cleaned.indexOf(sep);
            if (idx >= 4) {
                cleaned = cleaned.substring(0, idx).trim();
                break;
            }
        }
        if (cleaned.length() > 140) {
            cleaned = cleaned.substring(0, 140).trim();
        }
        return cleaned.isBlank() ? source.getDomain() : cleaned;
    }
}
