package com.syllect.intelligence.platform.ai.service;

import com.syllect.intelligence.infrastructure.persistence.ClaimEntity;
import com.syllect.intelligence.infrastructure.persistence.EntityRecord;
import com.syllect.intelligence.platform.ai.ModelProfile;
import com.syllect.intelligence.platform.ai.PromptRegistry;
import com.syllect.intelligence.platform.ai.PromptTemplate;
import com.syllect.intelligence.platform.ai.StructuredAiClient;
import com.syllect.intelligence.platform.ai.StructuredAiClient.StructuredResult;
import com.syllect.intelligence.platform.entity.EntityService;
import com.syllect.intelligence.platform.evidence.ClaimService;
import com.syllect.intelligence.platform.evidence.VerificationStatus;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class EvidenceAnalystService {

    private final EntityService entityService;
    private final ClaimService claimService;
    private final StructuredAiClient aiClient;
    private final PromptRegistry promptRegistry;

    public EvidenceAnalystService(
            EntityService entityService,
            ClaimService claimService,
            StructuredAiClient aiClient,
            PromptRegistry promptRegistry) {
        this.entityService = entityService;
        this.claimService = claimService;
        this.aiClient = aiClient;
        this.promptRegistry = promptRegistry;
    }

    public EntityIntelligenceReport analyzeEntity(UUID ownerId, UUID entityId) {
        EntityRecord entity = entityService.getOwned(entityId, ownerId);
        List<ClaimEntity> claims = claimService.listClaimsForEntity(ownerId, entityId);

        StringBuilder claimsSummary = new StringBuilder();
        for (ClaimEntity c : claims) {
            claimsSummary.append("- [").append(c.getId()).append("] ")
                    .append(c.getPredicate()).append(" = ").append(c.getClaimValue())
                    .append(" (status=").append(c.getVerificationStatus())
                    .append(", provenance=").append(c.getProvenanceType())
                    .append(", confidence=").append(c.getConfidence()).append(")\n");
        }

        PromptTemplate analystPrompt = promptRegistry.get("evidence-analyst");
        StructuredResult<AnalysisReport> analysis = aiClient.execute(
                ownerId,
                null,
                null,
                "analyst",
                analystPrompt,
                ModelProfile.REASONING_ANALYSIS,
                "Entity: " + entity.getCanonicalName() + "\nClaims:\n" + claimsSummary,
                AnalysisReport.class,
                () -> deterministicAnalysisFallback(entity, claims)
        );

        PromptTemplate qualPrompt = promptRegistry.get("qualification-assistant");
        StructuredResult<QualificationAssessment> qualification = aiClient.execute(
                ownerId,
                null,
                null,
                "qualification",
                qualPrompt,
                ModelProfile.HIGH_QUALITY_SYNTHESIS,
                "Entity: " + entity.getCanonicalName() + "\nClaims:\n" + claimsSummary,
                QualificationAssessment.class,
                () -> deterministicQualificationFallback(claims)
        );

        return new EntityIntelligenceReport(
                entity.getId(),
                entity.getCanonicalName(),
                analysis.value(),
                qualification.value(),
                analysis.usedFallback() || qualification.usedFallback()
        );
    }

    private AnalysisReport deterministicAnalysisFallback(EntityRecord entity, List<ClaimEntity> claims) {
        List<String> verified = claims.stream()
                .filter(c -> c.getVerificationStatus() == VerificationStatus.VERIFIED)
                .map(c -> c.getPredicate() + ": " + c.getClaimValue())
                .toList();
        List<String> gaps = claims.isEmpty()
                ? List.of("No claims recorded for " + entity.getCanonicalName())
                : claims.stream()
                        .filter(c -> c.getVerificationStatus() != VerificationStatus.VERIFIED)
                        .map(c -> c.getPredicate() + " (" + c.getVerificationStatus() + ")")
                        .toList();
        return new AnalysisReport(
                "Deterministic evidence summary for " + entity.getCanonicalName() + " across " + claims.size() + " claim(s).",
                verified,
                gaps,
                List.of()
        );
    }

    private QualificationAssessment deterministicQualificationFallback(List<ClaimEntity> claims) {
        long verifiedCount = claims.stream()
                .filter(c -> c.getVerificationStatus() == VerificationStatus.VERIFIED)
                .count();
        String fit = verifiedCount >= 2 ? "MEDIUM" : "INSUFFICIENT_DATA";
        List<String> ids = claims.stream().map(c -> c.getId().toString()).toList();
        return new QualificationAssessment(
                fit,
                "Deterministic fallback assessment based on " + verifiedCount + " verified claim(s).",
                ids
        );
    }

    public record AnalysisReport(
            String summary,
            List<String> verifiedFacts,
            List<String> gaps,
            List<String> inferences) {
    }

    public record QualificationAssessment(
            String fitLabel,
            String rationale,
            List<String> supportingClaimIds) {
    }

    public record EntityIntelligenceReport(
            UUID entityId,
            String canonicalName,
            AnalysisReport analysis,
            QualificationAssessment qualification,
            boolean usedFallback) {
    }
}
