package com.syllect.intelligence.platform.ai;

import java.util.List;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * First provider adapter using Spring AI's {@link OpenAiChatModel}.
 */
@Component
public class SpringAiOpenAiGateway implements AiGateway {

    private final String apiKey;
    private final String baseUrl;

    public SpringAiOpenAiGateway(
            @Value("${syllect.ai.openai.api-key:${OPENAI_API_KEY:}}") String apiKey,
            @Value("${syllect.ai.openai.base-url:https://api.openai.com}") String baseUrl) {
        this.apiKey = apiKey;
        this.baseUrl = baseUrl;
    }

    @Override
    public String providerId() {
        return "openai";
    }

    @Override
    public boolean isConfigured() {
        return apiKey != null && !apiKey.isBlank() && !apiKey.startsWith("replace_with_");
    }

    @Override
    public AiCompletionResponse complete(AiCompletionRequest request) {
        if (!isConfigured()) {
            throw new AiGatewayException("OpenAI provider is not configured (missing OPENAI_API_KEY)", false);
        }

        long start = System.currentTimeMillis();
        try {
            OpenAiApi openAiApi = OpenAiApi.builder()
                    .baseUrl(baseUrl)
                    .apiKey(apiKey)
                    .build();

            ModelProfile profile = request.modelProfile() != null
                    ? request.modelProfile()
                    : request.prompt().defaultProfile();

            OpenAiChatOptions options = OpenAiChatOptions.builder()
                    .model(profile.getDefaultModel())
                    .temperature(profile.getTemperature())
                    .maxTokens(profile.getMaxTokens())
                    .build();

            OpenAiChatModel chatModel = OpenAiChatModel.builder()
                    .openAiApi(openAiApi)
                    .defaultOptions(options)
                    .build();

            Prompt springPrompt = new Prompt(List.of(
                    new SystemMessage(request.prompt().systemInstruction()),
                    new UserMessage(request.userMessage())
            ));

            ChatResponse response = chatModel.call(springPrompt);
            long latencyMs = System.currentTimeMillis() - start;
            String content = response.getResult() != null && response.getResult().getOutput() != null
                    ? response.getResult().getOutput().getText()
                    : "";

            int inputTokens = 0;
            int outputTokens = 0;
            if (response.getMetadata() != null && response.getMetadata().getUsage() != null) {
                Usage usage = response.getMetadata().getUsage();
                inputTokens = usage.getPromptTokens() != null ? usage.getPromptTokens() : 0;
                outputTokens = usage.getCompletionTokens() != null ? usage.getCompletionTokens() : 0;
            }
            double cost = profile.estimateCostUsd(inputTokens, outputTokens);

            return new AiCompletionResponse(
                    providerId(),
                    profile.getDefaultModel(),
                    content,
                    inputTokens,
                    outputTokens,
                    latencyMs,
                    cost
            );
        } catch (AiGatewayException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new AiGatewayException("OpenAI call failed: " + ex.getMessage(), true, ex);
        }
    }
}
