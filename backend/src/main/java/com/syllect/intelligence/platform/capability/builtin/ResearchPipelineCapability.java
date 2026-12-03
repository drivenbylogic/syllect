package com.syllect.intelligence.platform.capability.builtin;

import com.syllect.intelligence.acquisition.document.DocumentProcessingService;
import com.syllect.intelligence.acquisition.search.DiscoveryService;
import com.syllect.intelligence.acquisition.search.DiscoveryService.DiscoveryOutcome;
import com.syllect.intelligence.application.ResearchRunStatus;
import com.syllect.intelligence.infrastructure.persistence.DocumentEntity;
import com.syllect.intelligence.infrastructure.persistence.EntityRecord;
import com.syllect.intelligence.infrastructure.persistence.QualificationResultEntity;
import com.syllect.intelligence.infrastructure.persistence.ResearchRunEntity;
import com.syllect.intelligence.infrastructure.persistence.ResearchRunRepository;
import com.syllect.intelligence.infrastructure.persistence.SourceEntity;
import com.syllect.intelligence.infrastructure.persistence.SourceRepository;
import com.syllect.intelligence.platform.ai.service.AiExtractionService;
import com.syllect.intelligence.platform.ai.service.QueryGeneratorService;
import com.syllect.intelligence.platform.analysis.QualificationResultService;
import com.syllect.intelligence.platform.capability.CapabilityContext;
import com.syllect.intelligence.platform.capability.CapabilityDescriptor;
import com.syllect.intelligence.platform.capability.CapabilityExecutionException;
import com.syllect.intelligence.platform.capability.CapabilityField;
import com.syllect.intelligence.platform.capability.CapabilityField.FieldType;
import com.syllect.intelligence.platform.capability.CapabilityHandler;
import com.syllect.intelligence.platform.capability.CapabilityResult;
import com.syllect.intelligence.platform.entity.EntityService;
import com.syllect.intelligence.platform.source.DocumentStatus;
import com.syllect.intelligence.platform.source.SourceStatus;
import java.util.ArrayList;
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
 * Executes the full end-to-end research pipeline for a ResearchRun:
 * Query generation -> Discovery -> Fetch & Document Processing -> Entity Resolution ->
 * Claim Extraction -> Qualification Results.
 */
@Component
public class ResearchPipelineCapability implements CapabilityHandler {

    private static final Logger log = LoggerFactory.getLogger(ResearchPipelineCapability.class);
    private static final int DEFAULT_MAX_SOURCES = 5;

    private static final CapabilityDescriptor DESCRIPTOR = new CapabilityDescriptor(
            "research.pipeline",
            "1.0.0",
            "Runs end-to-end discovery, fetch, document processing, entity resolution, claim extraction, and qualification for a research run.",
            List.of(
                    new CapabilityField("researchRunId", FieldType.STRING, true, "Research run UUID"),
                    new CapabilityField("objective", FieldType.STRING, true, "Research objective"),
                    new CapabilityField("outcomeProfile", FieldType.STRING, true, "Outcome profile ID"),
                    new CapabilityField("maxSources", FieldType.INTEGER, false, "Maximum discovered sources to fetch and process (default 5)")
            ),
            List.of(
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
    private final QueryGeneratorService queryGeneratorService;
    private final DiscoveryService discoveryService;
    private final DocumentProcessingService documentProcessingService;
    private final EntityService entityService;
    private final AiExtractionService aiExtractionService;
    private final ObjectProvider<QualificationResultService> qualificationResultServiceProvider;

    public ResearchPipelineCapability(
            ResearchRunRepository researchRunRepository,
            SourceRepository sourceRepository,
            QueryGeneratorService queryGeneratorService,
            DiscoveryService discoveryService,
            DocumentProcessingService documentProcessingService,
            EntityService entityService,
            AiExtractionService aiExtractionService,
            ObjectProvider<QualificationResultService> qualificationResultServiceProvider) {
        this.researchRunRepository = researchRunRepository;
        this.sourceRepository = sourceRepository;
        this.queryGeneratorService = queryGeneratorService;
        this.discoveryService = discoveryService;
        this.documentProcessingService = documentProcessingService;
        this.entityService = entityService;
        this.aiExtractionService = aiExtractionService;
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
            List<String> queries = queryGeneratorService.generateQueries(ownerId, workflowRunId, objective, 2);
            List<SourceEntity> discovered = new ArrayList<>();
            Set<String> seenUrls = new LinkedHashSet<>();

            for (String query : queries) {
                DiscoveryOutcome outcome = discoveryService.discover(ownerId, workflowRunId, researchRunId, query, 5);
                for (SourceEntity src : outcome.sources()) {
                    if (seenUrls.add(src.getUrl())) {
                        discovered.add(src);
                    }
                }
            }

            int docsProcessed = 0;
            int entitiesResolved = 0;
            int resultsQualified = 0;
            List<String> sourceErrors = new ArrayList<>();
            List<String> resultIds = new ArrayList<>();

            int limit = Math.min(maxSources, discovered.size());
            for (int i = 0; i < limit; i++) {
                SourceEntity source = discovered.get(i);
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

            updateRunStatus(researchRunId, ResearchRunStatus.COMPLETED);

            Map<String, Object> output = new LinkedHashMap<>();
            output.put("queries", queries);
            output.put("sourcesDiscovered", discovered.size());
            output.put("documentsProcessed", docsProcessed);
            output.put("entitiesResolved", entitiesResolved);
            output.put("resultsQualified", resultsQualified);
            output.put("resultIds", resultIds);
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
