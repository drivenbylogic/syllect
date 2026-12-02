package com.syllect.intelligence.application;

import java.util.Arrays;
import java.util.Optional;

/**
 * Minimal Phase 1 outcome profile registry metadata.
 */
public enum OutcomeProfile {
    COMMERCIAL_PROSPECTING("commercial-prospecting", "Commercial Prospecting",
            "Identify organizations that may need web, software, or automation services and public contact routes."),
    CSR_INTELLIGENCE("csr-intelligence", "CSR Intelligence",
            "Discover corporate CSR programs, focus themes, eligibility, and official CSR contact channels."),
    GENERAL_RESEARCH("general-research", "General Research",
            "Structured topic research with evidence-backed findings and synthesis.");

    private final String id;
    private final String displayName;
    private final String description;

    OutcomeProfile(String id, String displayName, String description) {
        this.id = id;
        this.displayName = displayName;
        this.description = description;
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }

    public static Optional<OutcomeProfile> fromId(String id) {
        if (id == null) {
            return Optional.empty();
        }
        return Arrays.stream(values())
                .filter(p -> p.id.equalsIgnoreCase(id.trim()))
                .findFirst();
    }
}
