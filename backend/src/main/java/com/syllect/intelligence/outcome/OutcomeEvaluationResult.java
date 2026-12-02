package com.syllect.intelligence.outcome;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public record OutcomeEvaluationResult(
        String moduleId,
        String moduleVersion,
        String schemaVersion,
        double score,
        String qualificationLabel,
        List<ObservationItem> observations,
        List<String> inferences,
        List<String> recommendations,
        List<UUID> evidenceIds,
        Map<String, Object> structuredOutput) {

    public record ObservationItem(
            UUID claimId,
            String predicate,
            String value,
            String verificationStatus,
            double confidence,
            List<UUID> evidenceIds) {
    }
}
