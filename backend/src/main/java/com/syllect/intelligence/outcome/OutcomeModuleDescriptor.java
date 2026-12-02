package com.syllect.intelligence.outcome;

import java.util.List;

public record OutcomeModuleDescriptor(
        String id,
        String version,
        String displayName,
        String description,
        List<OutcomeField> inputSchema,
        List<String> extractionSchemaFields,
        String outputSchemaVersion,
        List<ScoringRule> scoringRules,
        int defaultMaxTasks,
        int defaultMaxDurationSeconds,
        String promptFocus) {
}
