package com.syllect.intelligence.platform.workflow;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "syllect.workflow")
public class WorkflowProperties {

    private int workerThreads = 4;
    private long pollIntervalMs = 250;
    private long leaseDurationSeconds = 60;
    private long recoveryIntervalMs = 5000;
    private long baseRetryDelayMs = 500;
    private boolean schedulerEnabled = true;

    public int getWorkerThreads() {
        return workerThreads;
    }

    public void setWorkerThreads(int workerThreads) {
        this.workerThreads = workerThreads;
    }

    public long getPollIntervalMs() {
        return pollIntervalMs;
    }

    public void setPollIntervalMs(long pollIntervalMs) {
        this.pollIntervalMs = pollIntervalMs;
    }

    public long getLeaseDurationSeconds() {
        return leaseDurationSeconds;
    }

    public void setLeaseDurationSeconds(long leaseDurationSeconds) {
        this.leaseDurationSeconds = leaseDurationSeconds;
    }

    public long getRecoveryIntervalMs() {
        return recoveryIntervalMs;
    }

    public void setRecoveryIntervalMs(long recoveryIntervalMs) {
        this.recoveryIntervalMs = recoveryIntervalMs;
    }

    public long getBaseRetryDelayMs() {
        return baseRetryDelayMs;
    }

    public void setBaseRetryDelayMs(long baseRetryDelayMs) {
        this.baseRetryDelayMs = baseRetryDelayMs;
    }

    public boolean isSchedulerEnabled() {
        return schedulerEnabled;
    }

    public void setSchedulerEnabled(boolean schedulerEnabled) {
        this.schedulerEnabled = schedulerEnabled;
    }
}
