package com.syllect.intelligence.platform.ai;

public interface AiGateway {

    String providerId();

    boolean isConfigured();

    AiCompletionResponse complete(AiCompletionRequest request);
}
