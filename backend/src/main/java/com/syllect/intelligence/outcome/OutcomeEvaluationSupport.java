package com.syllect.intelligence.outcome;

import com.syllect.intelligence.application.BadRequestException;
import com.syllect.intelligence.infrastructure.persistence.ClaimEntity;
import com.syllect.intelligence.outcome.OutcomeEvaluationResult.ObservationItem;
import com.syllect.intelligence.platform.evidence.ClaimService.EvidenceLinkView;
import com.syllect.intelligence.platform.evidence.ProvenanceType;
import com.syllect.intelligence.platform.evidence.VerificationStatus;
import com.syllect.intelligence.platform.workflow.ConditionType;
import com.syllect.intelligence.platform.workflow.WorkflowDefinitionSpec;
import com.syllect.intelligence.platform.workflow.WorkflowDefinitionSpec.WorkflowNodeSpec;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Shared helpers for outcome modules to build core-capability workflow templates
 * and map claims/evidence into distinct observations, inferences, and recommendations.
 */
public final class OutcomeEvaluationSupport {

    private OutcomeEvaluationSupport() {
    }

    public static void requireNonBlankString(Map<String, Object> inputs, String key, String moduleId) {
        Object val = inputs != null ? inputs.get(key) : null;
        if (!(val instanceof String s) || s.isBlank()) {
            throw new BadRequestException(
                    "Outcome module '" + moduleId + "' requires non-blank input '" + key + "'");
        }
    }

    public static String optionalString(Map<String, Object> inputs, String key) {
        if (inputs == null) {
            return "";
        }
        Object val = inputs.get(key);
        return val instanceof String s ? s.trim() : "";
    }

    public static WorkflowDefinitionSpec buildStandardWorkflow(
            String workflowName,
            String searchQuery,
            String targetUrl,
            int maxTasks,
            int maxDurationSeconds) {
        if (targetUrl != null && !targetUrl.isBlank()) {
            return new WorkflowDefinitionSpec(
                    workflowName,
                    1,
                    List.of(
                            new WorkflowNodeSpec("fetch", "acquisition.fetch",
                                    Map.of("url", targetUrl.trim()), List.of(),
                                    ConditionType.ON_ALL_SUCCESS, null, null, false),
                            new WorkflowNodeSpec("process", "processing.document",
                                    Map.of(), List.of("fetch"),
                                    ConditionType.ON_ALL_SUCCESS, null, null, false),
                            new WorkflowNodeSpec("extract", "processing.extract",
                                    Map.of("schema", "organization-profile"), List.of("process"),
                                    ConditionType.ON_ALL_SUCCESS, null, null, false)
                    ),
                    maxTasks,
                    maxDurationSeconds
            );
        }

        return new WorkflowDefinitionSpec(
                workflowName,
                1,
                List.of(
                        new WorkflowNodeSpec("discover", "acquisition.search",
                                Map.of("query", searchQuery, "limit", 5), List.of(),
                                ConditionType.ON_ALL_SUCCESS, null, null, false),
                        new WorkflowNodeSpec("aggregate", "core.merge",
                                Map.of("summary", workflowName + " discovery summary"), List.of("discover"),
                                ConditionType.ON_ALL_SUCCESS, null, null, false)
                ),
                maxTasks,
                maxDurationSeconds
        );
    }

    public static List<ObservationItem> buildObservations(
            List<ClaimEntity> claims,
            Map<UUID, List<EvidenceLinkView>> evidenceByClaimId,
            Set<UUID> allEvidenceIdsOut) {
        List<ObservationItem> observations = new ArrayList<>();
        for (ClaimEntity claim : claims) {
            if (claim.getProvenanceType() == ProvenanceType.INFERRED) {
                continue;
            }
            List<EvidenceLinkView> links = evidenceByClaimId.getOrDefault(claim.getId(), List.of());
            List<UUID> evIds = links.stream().map(l -> l.evidence().getId()).toList();
            allEvidenceIdsOut.addAll(evIds);
            observations.add(new ObservationItem(
                    claim.getId(),
                    claim.getPredicate(),
                    claim.getClaimValue(),
                    claim.getVerificationStatus().name(),
                    claim.getConfidence(),
                    evIds
            ));
        }
        return observations;
    }

    public static List<ClaimEntity> findByPredicates(List<ClaimEntity> claims, Set<String> predicates) {
        return claims.stream()
                .filter(c -> predicates.contains(c.getPredicate()))
                .toList();
    }

    public static boolean hasVerifiedOrSupportedClaim(List<ClaimEntity> claims, Set<String> predicates) {
        return claims.stream()
                .anyMatch(c -> predicates.contains(c.getPredicate())
                        && c.getVerificationStatus() != VerificationStatus.CONTRADICTED
                        && c.getVerificationStatus() != VerificationStatus.STALE);
    }

    public static String qualificationLabel(double score, int observationCount) {
        if (observationCount == 0) {
            return "INSUFFICIENT_DATA";
        }
        if (score >= 0.70) {
            return "HIGH";
        }
        if (score >= 0.40) {
            return "MEDIUM";
        }
        return "LOW";
    }

    public static List<UUID> dedupeIds(Set<UUID> ids) {
        return new ArrayList<>(new LinkedHashSet<>(ids));
    }
}
