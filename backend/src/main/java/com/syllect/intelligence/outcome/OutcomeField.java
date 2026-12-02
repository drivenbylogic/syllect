package com.syllect.intelligence.outcome;

public record OutcomeField(
        String name,
        String type,
        boolean required,
        String description) {
}
