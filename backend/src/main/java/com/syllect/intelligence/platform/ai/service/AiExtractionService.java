package com.syllect.intelligence.platform.ai.service;

import com.syllect.intelligence.application.BadRequestException;
import com.syllect.intelligence.application.ResourceNotFoundException;
import com.syllect.intelligence.infrastructure.persistence.ClaimEntity;
import com.syllect.intelligence.infrastructure.persistence.DocumentEntity;
import com.syllect.intelligence.infrastructure.persistence.DocumentRepository;
import com.syllect.intelligence.infrastructure.persistence.DocumentSectionEntity;
import com.syllect.intelligence.infrastructure.persistence.DocumentSectionRepository;
import com.syllect.intelligence.infrastructure.persistence.EvidenceEntity;
import com.syllect.intelligence.platform.ai.ModelProfile;
import com.syllect.intelligence.platform.ai.PromptRegistry;
import com.syllect.intelligence.platform.ai.PromptTemplate;
import com.syllect.intelligence.platform.ai.StructuredAiClient;
import com.syllect.intelligence.platform.ai.StructuredAiClient.StructuredResult;
import com.syllect.intelligence.platform.entity.EntityService;
import com.syllect.intelligence.platform.evidence.ClaimService;
import com.syllect.intelligence.platform.evidence.EvidenceStance;
import com.syllect.intelligence.platform.evidence.ExtractionMethod;
import com.syllect.intelligence.platform.evidence.ProvenanceType;
import com.syllect.intelligence.platform.source.DocumentStatus;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Extracts structured claims from processed documents using untrusted-data isolation
 * and verifies that extracted quotes are grounded in the document text.
 */
@Service
public class AiExtractionService {

    private final DocumentRepository documentRepository;
    private final DocumentSectionRepository sectionRepository;
    private final EntityService entityService;
    private final ClaimService claimService;
    private final StructuredAiClient aiClient;
    private final PromptRegistry promptRegistry;
    private final AiEvaluatorService evaluatorService;

    public AiExtractionService(
            DocumentRepository documentRepository,
            DocumentSectionRepository sectionRepository,
            EntityService entityService,
            ClaimService claimService,
            StructuredAiClient aiClient,
            PromptRegistry promptRegistry,
            AiEvaluatorService evaluatorService) {
        this.documentRepository = documentRepository;
        this.sectionRepository = sectionRepository;
        this.entityService = entityService;
        this.claimService = claimService;
        this.aiClient = aiClient;
        this.promptRegistry = promptRegistry;
        this.evaluatorService = evaluatorService;
    }

    @Transactional
    public ExtractionOutcome extractClaimsFromDocument(UUID ownerId, UUID documentId, UUID entityId) {
        DocumentEntity doc = documentRepository.findByIdAndOwnerId(documentId, ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("Document not found"));
        if (doc.getStatus() != DocumentStatus.PROCESSED) {
            throw new BadRequestException("Document must be PROCESSED before extraction");
        }
        entityService.getOwned(entityId, ownerId);

        List<DocumentSectionEntity> sections = sectionRepository.findByDocumentIdOrderBySectionIndexAsc(doc.getId());
        StringBuilder rawContent = new StringBuilder();
        for (DocumentSectionEntity sec : sections) {
            rawContent.append("[").append(sec.getLocator()).append("] ")
                    .append(sec.getNormalizedText()).append("\n\n");
        }
        String combinedLower = rawContent.toString().toLowerCase(Locale.ROOT);

        PromptTemplate prompt = promptRegistry.get("structured-extractor");
        String userMessage = "Extract key organization facts from this document:\n"
                + promptRegistry.wrapUntrustedData(rawContent.toString());

        StructuredResult<ExtractedClaimsPayload> aiRes = aiClient.execute(
                ownerId,
                doc.getWorkflowRunId(),
                null,
                "extractor",
                prompt,
                ModelProfile.STRUCTURED_EXTRACTION,
                userMessage,
                ExtractedClaimsPayload.class,
                () -> new ExtractedClaimsPayload(List.of())
        );

        List<ClaimEntity> createdClaims = new ArrayList<>();
        int ungroundedRejected = 0;

        if (aiRes.value().claims() != null) {
            for (ExtractedClaimItem item : aiRes.value().claims()) {
                if (item.predicate() == null || item.predicate().isBlank()
                        || item.value() == null || item.value().isBlank()
                        || item.excerpt() == null || item.excerpt().isBlank()) {
                    continue;
                }
                // Grounding check: excerpt must appear in the actual document text
                if (!combinedLower.contains(item.excerpt().trim().toLowerCase(Locale.ROOT))) {
                    ungroundedRejected++;
                    continue;
                }

                EvidenceEntity ev = claimService.createEvidence(
                        ownerId,
                        doc.getSourceId(),
                        doc.getId(),
                        null,
                        item.locator(),
                        item.excerpt(),
                        ExtractionMethod.AI_EXTRACTED,
                        doc.getProcessedAt()
                );

                ClaimEntity claim = claimService.createClaim(
                        ownerId,
                        entityId,
                        item.predicate(),
                        item.value(),
                        ProvenanceType.SOURCE_BACKED,
                        doc.getProcessedAt(),
                        null,
                        List.of(ev.getId()),
                        EvidenceStance.SUPPORTING
                );
                createdClaims.add(claim);
            }
        }

        int total = createdClaims.size() + ungroundedRejected;
        double groundingScore = total == 0 ? 1.0 : (double) createdClaims.size() / total;
        evaluatorService.recordEvaluation(ownerId, doc.getWorkflowRunId(), "GROUNDING",
                groundingScore, ungroundedRejected == 0,
                Map.of("createdClaims", createdClaims.size(), "ungroundedRejected", ungroundedRejected));

        return new ExtractionOutcome(createdClaims, ungroundedRejected, aiRes.usedFallback());
    }

    public record ExtractedClaimItem(String predicate, String value, String locator, String excerpt) {
    }

    public record ExtractedClaimsPayload(List<ExtractedClaimItem> claims) {
    }

    public record ExtractionOutcome(List<ClaimEntity> claims, int ungroundedRejected, boolean usedFallback) {
    }
}
