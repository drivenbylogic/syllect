package com.syllect.intelligence.platform.policy;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "syllect.governance")
public class GovernanceProperties {

    private boolean aiEnabled = true;
    private boolean acquisitionEnabled = true;
    private int maxActiveWorkflowsPerUser = 5;
    private int maxAiCallsPerUserPerHour = 100;
    private double maxAiCostPerUserPerDayUsd = 5.0;
    private int apiRateLimitPerMinute = 180;
    private int executionLogRetentionDays = 30;

    public boolean isAiEnabled() {
        return aiEnabled;
    }

    public void setAiEnabled(boolean aiEnabled) {
        this.aiEnabled = aiEnabled;
    }

    public boolean isAcquisitionEnabled() {
        return acquisitionEnabled;
    }

    public void setAcquisitionEnabled(boolean acquisitionEnabled) {
        this.acquisitionEnabled = acquisitionEnabled;
    }

    public int getMaxActiveWorkflowsPerUser() {
        return maxActiveWorkflowsPerUser;
    }

    public void setMaxActiveWorkflowsPerUser(int maxActiveWorkflowsPerUser) {
        this.maxActiveWorkflowsPerUser = maxActiveWorkflowsPerUser;
    }

    public int getMaxAiCallsPerUserPerHour() {
        return maxAiCallsPerUserPerHour;
    }

    public void setMaxAiCallsPerUserPerHour(int maxAiCallsPerUserPerHour) {
        this.maxAiCallsPerUserPerHour = maxAiCallsPerUserPerHour;
    }

    public double getMaxAiCostPerUserPerDayUsd() {
        return maxAiCostPerUserPerDayUsd;
    }

    public void setMaxAiCostPerUserPerDayUsd(double maxAiCostPerUserPerDayUsd) {
        this.maxAiCostPerUserPerDayUsd = maxAiCostPerUserPerDayUsd;
    }

    public int getApiRateLimitPerMinute() {
        return apiRateLimitPerMinute;
    }

    public void setApiRateLimitPerMinute(int apiRateLimitPerMinute) {
        this.apiRateLimitPerMinute = apiRateLimitPerMinute;
    }

    public int getExecutionLogRetentionDays() {
        return executionLogRetentionDays;
    }

    public void setExecutionLogRetentionDays(int executionLogRetentionDays) {
        this.executionLogRetentionDays = executionLogRetentionDays;
    }
}
