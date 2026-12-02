package com.syllect.intelligence.platform.capability;

import java.util.Collections;
import java.util.Map;

public record CapabilityResult(Map<String, Object> output) {

    public CapabilityResult {
        output = output == null ? Map.of() : Collections.unmodifiableMap(output);
    }
}
