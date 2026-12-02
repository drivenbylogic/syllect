package com.syllect.intelligence.platform.ai;

public record PromptTemplate(
        String id,
        String version,
        ModelProfile defaultProfile,
        String systemInstruction) {
}
