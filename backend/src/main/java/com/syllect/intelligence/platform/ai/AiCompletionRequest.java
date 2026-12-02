package com.syllect.intelligence.platform.ai;

public record AiCompletionRequest(
        String taskKey,
        PromptTemplate prompt,
        ModelProfile modelProfile,
        String userMessage) {
}
