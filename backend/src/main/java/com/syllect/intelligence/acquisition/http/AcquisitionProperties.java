package com.syllect.intelligence.acquisition.http;

import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "syllect.acquisition")
public class AcquisitionProperties {

    private String userAgent = "SyllectBot/0.1 (+https://github.com/drivenbylogic/syllect)";
    private int connectTimeoutMs = 5000;
    private int requestTimeoutMs = 15000;
    private int maxResponseBytes = 2_097_152;
    private int maxRedirects = 5;
    private int maxRequestsPerDomainPerRun = 10;
    private int maxConcurrentPerDomain = 2;
    private long minDomainDelayMs = 250;
    private List<String> allowedDomains = new ArrayList<>();
    private List<String> blockedDomains = new ArrayList<>();
    private boolean allowPrivateNetworks = false;

    public String getUserAgent() {
        return userAgent;
    }

    public void setUserAgent(String userAgent) {
        this.userAgent = userAgent;
    }

    public int getConnectTimeoutMs() {
        return connectTimeoutMs;
    }

    public void setConnectTimeoutMs(int connectTimeoutMs) {
        this.connectTimeoutMs = connectTimeoutMs;
    }

    public int getRequestTimeoutMs() {
        return requestTimeoutMs;
    }

    public void setRequestTimeoutMs(int requestTimeoutMs) {
        this.requestTimeoutMs = requestTimeoutMs;
    }

    public int getMaxResponseBytes() {
        return maxResponseBytes;
    }

    public void setMaxResponseBytes(int maxResponseBytes) {
        this.maxResponseBytes = maxResponseBytes;
    }

    public int getMaxRedirects() {
        return maxRedirects;
    }

    public void setMaxRedirects(int maxRedirects) {
        this.maxRedirects = maxRedirects;
    }

    public int getMaxRequestsPerDomainPerRun() {
        return maxRequestsPerDomainPerRun;
    }

    public void setMaxRequestsPerDomainPerRun(int maxRequestsPerDomainPerRun) {
        this.maxRequestsPerDomainPerRun = maxRequestsPerDomainPerRun;
    }

    public int getMaxConcurrentPerDomain() {
        return maxConcurrentPerDomain;
    }

    public void setMaxConcurrentPerDomain(int maxConcurrentPerDomain) {
        this.maxConcurrentPerDomain = maxConcurrentPerDomain;
    }

    public long getMinDomainDelayMs() {
        return minDomainDelayMs;
    }

    public void setMinDomainDelayMs(long minDomainDelayMs) {
        this.minDomainDelayMs = minDomainDelayMs;
    }

    public List<String> getAllowedDomains() {
        return allowedDomains;
    }

    public void setAllowedDomains(List<String> allowedDomains) {
        this.allowedDomains = allowedDomains;
    }

    public List<String> getBlockedDomains() {
        return blockedDomains;
    }

    public void setBlockedDomains(List<String> blockedDomains) {
        this.blockedDomains = blockedDomains;
    }

    public boolean isAllowPrivateNetworks() {
        return allowPrivateNetworks;
    }

    public void setAllowPrivateNetworks(boolean allowPrivateNetworks) {
        this.allowPrivateNetworks = allowPrivateNetworks;
    }
}
