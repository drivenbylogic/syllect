package com.syllect.intelligence.platform.analysis;

import com.syllect.intelligence.application.BadRequestException;
import com.syllect.intelligence.infrastructure.persistence.ClaimEntity;
import com.syllect.intelligence.infrastructure.persistence.EntityRecord;
import com.syllect.intelligence.outcome.OutcomeEvaluationResult.ObservationItem;
import com.syllect.intelligence.outcome.OutcomeEvaluationSupport;
import com.syllect.intelligence.platform.entity.EntityStatus;
import com.syllect.intelligence.platform.evidence.ClaimService.EvidenceLinkView;
import com.syllect.intelligence.platform.evidence.VerificationStatus;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Reproducible, explainable qualification scoring engine with weighted criteria,
 * hard filters, explicit missing-data handling, and score versioning.
 */
@Service
public class QualificationScoringService {

    public static final String CURRENT_SCORE_VERSION = "1.0.0";
    private static final double QUALIFIED_THRESHOLD = 0.60;

    private static final Map<String, List<CriterionSpec>> MODULE_CRITERIA = Map.of(
            "commercial-prospecting", List.of(
                    new CriterionSpec("industry_geography_match", 0.35, true,
                            Set.of("industry", "geography", "location"),
                            "Organization matches target industry or geography"),
                    new CriterionSpec("digital_signal", 0.35, false,
                            Set.of("digital_signal", "website_signal", "offering", "service_need"),
                            "Observed digital capability or service-need signals"),
                    new CriterionSpec("business_contact_route", 0.30, false,
                            Set.of("contact_route", "business_email", "sales_email", "phone"),
                            "Official role-based business contact route")
            ),
            "csr-intelligence", List.of(
                    new CriterionSpec("csr_program_theme", 0.40, true,
                            Set.of("csr_program", "focus_theme"),
                            "Documented CSR program or focus theme"),
                    new CriterionSpec("eligibility_geography", 0.30, false,
                            Set.of("eligibility", "geography"),
                            "Explicit eligibility or geographic alignment"),
                    new CriterionSpec("official_csr_channel", 0.30, false,
                            Set.of("csr_contact", "partnership_route", "csr_email"),
                            "Official CSR or foundation contact channel")
            ),
            "general-research", List.of(
                    new CriterionSpec("primary_findings", 0.60, true,
                            Set.of("finding", "fact", "metric", "source_claim", "offering", "industry"),
                            "Evidence-backed research findings"),
                    new CriterionSpec("corroboration", 0.40, false,
                            Set.of("finding", "fact", "metric", "source_claim"),
                            "Independent verification across sources")
            )
    );

    public ScoringOutcome score(
            EntityRecord entity,
            String outcomeModuleId,
            List<ClaimEntity> claims,
            Map<UUID, List<EvidenceLinkView>> evidenceByClaimId,
            Map<String, Double> customWeights,
            boolean strictHardFilters) {
        List<CriterionSpec> specs = MODULE_CRITERIA.get(outcomeModuleId);
        if (specs == null) {
            throw new BadRequestException("Unsupported outcome module for scoring: " + outcomeModuleId);
        }

        List<String> exclusionReasons = new ArrayList<>();
        if (entity.getStatus() == EntityStatus.MERGED) {
            exclusionReasons.add("Entity is merged into " + entity.getMergedIntoEntityId());
        }

        Set<UUID> allEvidenceIds = new LinkedHashSet<>();
        List<ObservationItem> observations = OutcomeEvaluationSupport.buildObservations(
                claims, evidenceByClaimId, allEvidenceIds);

        List<String> uncertaintyNotes = new ArrayList<>();
        for (ClaimEntity c : claims) {
            if (c.getVerificationStatus() == VerificationStatus.CONTRADICTED) {
                uncertaintyNotes.add("Contradicted claim on '" + c.getPredicate() + "': " + c.getClaimValue());
            } else if (c.getVerificationStatus() == VerificationStatus.STALE) {
                uncertaintyNotes.add("Stale claim on '" + c.getPredicate() + "' (freshness expired)");
            }
        }

        double totalWeight = 0.0;
        double earnedTotal = 0.0;
        List<ScoreFactor> breakdown = new ArrayList<>();

        for (CriterionSpec spec : specs) {
            double weight = resolveWeight(spec, customWeights);
            totalWeight += weight;

            List<ClaimEntity> matching = claims.stream()
                    .filter(c -> spec.predicates().contains(c.getPredicate()))
                    .toList();

            if (matching.isEmpty()) {
                breakdown.add(new ScoreFactor(
                        spec.criterion(), weight, 0.0, weight, true, List.of(),
                        "Missing data: no evidence-backed claims for " + spec.criterion()));
                if (strictHardFilters && spec.hardFilter()) {
                    exclusionReasons.add("Hard filter failed: missing required criterion '" + spec.criterion() + "'");
                }
                continue;
            }

            List<ClaimEntity> nonContradicted = matching.stream()
                    .filter(c -> c.getVerificationStatus() != VerificationStatus.CONTRADICTED)
                    .toList();

            if (nonContradicted.isEmpty()) {
                breakdown.add(new ScoreFactor(
                        spec.criterion(), weight, 0.0, weight, false, List.of(),
                        "All matching claims for '" + spec.criterion() + "' are CONTRADICTED"));
                if (strictHardFilters && spec.hardFilter()) {
                    exclusionReasons.add("Hard filter failed: '" + spec.criterion() + "' is contradicted");
                }
                continue;
            }

            Set<UUID> factorEvIds = new LinkedHashSet<>();
            double bestFactorRatio = 0.0;
            for (ClaimEntity c : nonContradicted) {
                double ratio = switch (c.getVerificationStatus()) {
                    case VERIFIED -> 1.0;
                    case UNVERIFIED -> 0.85;
                    case STALE -> 0.50;
                    case CONTRADICTED -> 0.0;
                };
                if ("corroboration".equals(spec.criterion()) && c.getVerificationStatus() != VerificationStatus.VERIFIED) {
                    ratio = 0.35;
                }
                bestFactorRatio = Math.max(bestFactorRatio, ratio);
                for (EvidenceLinkView link : evidenceByClaimId.getOrDefault(c.getId(), List.of())) {
                    factorEvIds.add(link.evidence().getId());
                }
            }

            double earned = round4(weight * bestFactorRatio);
            earnedTotal += earned;
            breakdown.add(new ScoreFactor(
                    spec.criterion(),
                    weight,
                    earned,
                    weight,
                    false,
                    List.copyOf(factorEvIds),
                    spec.description() + " (score ratio=" + bestFactorRatio + ")"
            ));
        }

        double normalizedScore = totalWeight > 0.0 ? round4(earnedTotal / totalWeight) : 0.0;

        QualificationStatus status;
        if (!exclusionReasons.isEmpty()) {
            status = QualificationStatus.EXCLUDED;
        } else if (observations.isEmpty()) {
            status = QualificationStatus.INSUFFICIENT_DATA;
        } else if (normalizedScore >= QUALIFIED_THRESHOLD && uncertaintyNotes.isEmpty()) {
            status = QualificationStatus.QUALIFIED;
        } else if (normalizedScore >= 0.35) {
            status = QualificationStatus.NEEDS_REVIEW;
        } else {
            status = QualificationStatus.EXCLUDED;
            exclusionReasons.add("Score " + normalizedScore + " below qualification threshold");
        }

        List<String> inferences = new ArrayList<>();
        inferences.add("Scored with profile '" + outcomeModuleId + "' v" + CURRENT_SCORE_VERSION
                + " (" + breakdown.stream().filter(ScoreFactor::missingData).count() + " missing criteria).");

        List<String> recommendations = new ArrayList<>();
        if (status == QualificationStatus.QUALIFIED) {
            recommendations.add("Qualified for operator review and outreach preparation.");
        } else if (status == QualificationStatus.NEEDS_REVIEW) {
            recommendations.add("Review missing criteria or uncertainty notes before accepting.");
        } else {
            recommendations.add("Exclude or gather additional primary evidence before re-scoring.");
        }

        return new ScoringOutcome(
                CURRENT_SCORE_VERSION,
                normalizedScore,
                status,
                exclusionReasons,
                breakdown,
                observations,
                inferences,
                recommendations,
                uncertaintyNotes,
                List.copyOf(allEvidenceIds)
        );
    }

    private double resolveWeight(CriterionSpec spec, Map<String, Double> customWeights) {
        if (customWeights != null && customWeights.containsKey(spec.criterion())) {
            double val = customWeights.get(spec.criterion());
            if (val < 0.0 || val > 10.0) {
                throw new BadRequestException("Weight for '" + spec.criterion() + "' must be between 0 and 10");
            }
            return val;
        }
        return spec.defaultWeight();
    }

    private double round4(double v) {
        return Math.round(v * 10_000.0) / 10_000.0;
    }

    private record CriterionSpec(
            String criterion,
            double defaultWeight,
            boolean hardFilter,
            Set<String> predicates,
            String description) {
    }

    public record ScoreFactor(
            String criterion,
            double weight,
            double earnedScore,
            double maxScore,
            boolean missingData,
            List<UUID> evidenceIds,
            String rationale) {
    }

    public record ScoringOutcome(
            String scoreVersion,
            double totalScore,
            QualificationStatus qualificationStatus,
            List<String> exclusionReasons,
            List<ScoreFactor> scoreBreakdown,
            List<ObservationItem> observations,
            List<String> inferences,
            List<String> recommendations,
            List<String> uncertaintyNotes,
            List<UUID> evidenceIds) {
    }
}
