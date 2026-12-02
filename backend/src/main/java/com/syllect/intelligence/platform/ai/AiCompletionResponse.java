package com.syllect.intelligence.platform.ai;

public record AiCompletionResponse(
        String providerId,
        String modelName,
        String content,
        int inputTokens,
        int outputTokens,
        long latencyMs,
        double estimatedCostUsd) {
}
