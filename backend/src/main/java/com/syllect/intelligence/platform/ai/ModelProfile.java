package com.syllect.intelligence.platform.ai;

public enum ModelProfile {
    FAST_QUERY("gpt-4o-mini", 0.2, 600, 0.00015, 0.00060),
    ECONOMICAL_CLASSIFICATION("gpt-4o-mini", 0.0, 400, 0.00015, 0.00060),
    STRUCTURED_EXTRACTION("gpt-4o-mini", 0.0, 1500, 0.00015, 0.00060),
    REASONING_ANALYSIS("gpt-4o", 0.1, 2000, 0.00250, 0.01000),
    HIGH_QUALITY_SYNTHESIS("gpt-4o", 0.2, 2500, 0.00250, 0.01000);

    private final String defaultModel;
    private final double temperature;
    private final int maxTokens;
    private final double costPer1kInputUsd;
    private final double costPer1kOutputUsd;

    ModelProfile(
            String defaultModel,
            double temperature,
            int maxTokens,
            double costPer1kInputUsd,
            double costPer1kOutputUsd) {
        this.defaultModel = defaultModel;
        this.temperature = temperature;
        this.maxTokens = maxTokens;
        this.costPer1kInputUsd = costPer1kInputUsd;
        this.costPer1kOutputUsd = costPer1kOutputUsd;
    }

    public String getDefaultModel() {
        return defaultModel;
    }

    public double getTemperature() {
        return temperature;
    }

    public int getMaxTokens() {
        return maxTokens;
    }

    public double estimateCostUsd(int inputTokens, int outputTokens) {
        return (inputTokens / 1000.0) * costPer1kInputUsd + (outputTokens / 1000.0) * costPer1kOutputUsd;
    }
}
