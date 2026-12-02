package com.syllect.intelligence.platform.capability;

import java.util.List;

public record CapabilityDescriptor(
        String id,
        String version,
        String description,
        List<CapabilityField> inputSchema,
        List<CapabilityField> outputSchema,
        int defaultTimeoutSeconds,
        int defaultMaxRetries) {
}
