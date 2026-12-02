package com.syllect.intelligence.acquisition.document;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "syllect.processing")
public class ProcessingProperties {

    private int maxBytes = 5_242_880;
    private int maxPdfPages = 100;
    private int maxSections = 200;
    private int maxChunkChars = 1500;
    private int previewChars = 1200;
    private boolean retainRawHtml = false;
    private boolean retainBinaryArtifacts = true;
    private String processingVersion = "1.0.0";

    public int getMaxBytes() {
        return maxBytes;
    }

    public void setMaxBytes(int maxBytes) {
        this.maxBytes = maxBytes;
    }

    public int getMaxPdfPages() {
        return maxPdfPages;
    }

    public void setMaxPdfPages(int maxPdfPages) {
        this.maxPdfPages = maxPdfPages;
    }

    public int getMaxSections() {
        return maxSections;
    }

    public void setMaxSections(int maxSections) {
        this.maxSections = maxSections;
    }

    public int getMaxChunkChars() {
        return maxChunkChars;
    }

    public void setMaxChunkChars(int maxChunkChars) {
        this.maxChunkChars = maxChunkChars;
    }

    public int getPreviewChars() {
        return previewChars;
    }

    public void setPreviewChars(int previewChars) {
        this.previewChars = previewChars;
    }

    public boolean isRetainRawHtml() {
        return retainRawHtml;
    }

    public void setRetainRawHtml(boolean retainRawHtml) {
        this.retainRawHtml = retainRawHtml;
    }

    public boolean isRetainBinaryArtifacts() {
        return retainBinaryArtifacts;
    }

    public void setRetainBinaryArtifacts(boolean retainBinaryArtifacts) {
        this.retainBinaryArtifacts = retainBinaryArtifacts;
    }

    public String getProcessingVersion() {
        return processingVersion;
    }

    public void setProcessingVersion(String processingVersion) {
        this.processingVersion = processingVersion;
    }
}
