package com.syllect.intelligence.infrastructure.persistence;

import com.syllect.intelligence.platform.source.DocumentStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "documents")
public class DocumentEntity {

    @Id
    private UUID id;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(name = "source_id", nullable = false)
    private UUID sourceId;

    @Column(name = "workflow_run_id")
    private UUID workflowRunId;

    @Column(name = "detected_mime_type", nullable = false, length = 255)
    private String detectedMimeType;

    @Column(name = "processing_version", nullable = false, length = 32)
    private String processingVersion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private DocumentStatus status;

    @Column(columnDefinition = "TEXT")
    private String title;

    @Column(length = 32)
    private String language;

    @Column(name = "page_count")
    private Integer pageCount;

    @Column(name = "section_count", nullable = false)
    private int sectionCount;

    @Column(name = "normalized_char_count", nullable = false)
    private int normalizedCharCount;

    @Column(name = "content_hash", length = 128)
    private String contentHash;

    @Column(name = "artifact_key", length = 512)
    private String artifactKey;

    @Column(name = "normalized_text_preview", columnDefinition = "TEXT")
    private String normalizedTextPreview;

    @Column(name = "metadata_json", columnDefinition = "TEXT")
    private String metadataJson;

    @Column(name = "links_json", columnDefinition = "TEXT")
    private String linksJson;

    @Column(name = "extracted_data_json", columnDefinition = "TEXT")
    private String extractedDataJson;

    @Column(name = "failure_reason", columnDefinition = "TEXT")
    private String failureReason;

    @Column(name = "processed_at")
    private Instant processedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected DocumentEntity() {
    }

    public DocumentEntity(
            UUID id,
            UUID ownerId,
            UUID sourceId,
            UUID workflowRunId,
            String detectedMimeType,
            String processingVersion,
            DocumentStatus status) {
        this.id = id;
        this.ownerId = ownerId;
        this.sourceId = sourceId;
        this.workflowRunId = workflowRunId;
        this.detectedMimeType = detectedMimeType;
        this.processingVersion = processingVersion;
        this.status = status;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public UUID getSourceId() {
        return sourceId;
    }

    public UUID getWorkflowRunId() {
        return workflowRunId;
    }

    public String getDetectedMimeType() {
        return detectedMimeType;
    }

    public String getProcessingVersion() {
        return processingVersion;
    }

    public DocumentStatus getStatus() {
        return status;
    }

    public void setStatus(DocumentStatus status) {
        this.status = status;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getLanguage() {
        return language;
    }

    public void setLanguage(String language) {
        this.language = language;
    }

    public Integer getPageCount() {
        return pageCount;
    }

    public void setPageCount(Integer pageCount) {
        this.pageCount = pageCount;
    }

    public int getSectionCount() {
        return sectionCount;
    }

    public void setSectionCount(int sectionCount) {
        this.sectionCount = sectionCount;
    }

    public int getNormalizedCharCount() {
        return normalizedCharCount;
    }

    public void setNormalizedCharCount(int normalizedCharCount) {
        this.normalizedCharCount = normalizedCharCount;
    }

    public String getContentHash() {
        return contentHash;
    }

    public void setContentHash(String contentHash) {
        this.contentHash = contentHash;
    }

    public String getArtifactKey() {
        return artifactKey;
    }

    public void setArtifactKey(String artifactKey) {
        this.artifactKey = artifactKey;
    }

    public String getNormalizedTextPreview() {
        return normalizedTextPreview;
    }

    public void setNormalizedTextPreview(String normalizedTextPreview) {
        this.normalizedTextPreview = normalizedTextPreview;
    }

    public String getMetadataJson() {
        return metadataJson;
    }

    public void setMetadataJson(String metadataJson) {
        this.metadataJson = metadataJson;
    }

    public String getLinksJson() {
        return linksJson;
    }

    public void setLinksJson(String linksJson) {
        this.linksJson = linksJson;
    }

    public String getExtractedDataJson() {
        return extractedDataJson;
    }

    public void setExtractedDataJson(String extractedDataJson) {
        this.extractedDataJson = extractedDataJson;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public void setFailureReason(String failureReason) {
        this.failureReason = failureReason;
    }

    public Instant getProcessedAt() {
        return processedAt;
    }

    public void setProcessedAt(Instant processedAt) {
        this.processedAt = processedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
