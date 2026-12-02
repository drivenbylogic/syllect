package com.syllect.intelligence.outcome;

public record ScoringRule(
        String name,
        double weight,
        String description) {
}
