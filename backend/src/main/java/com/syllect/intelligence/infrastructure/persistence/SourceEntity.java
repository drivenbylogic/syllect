package com.syllect.intelligence.infrastructure.persistence;

import com.syllect.intelligence.platform.source.AcquisitionMethod;
import com.syllect.intelligence.platform.source.SourceStatus;
import com.syllect.intelligence.platform.source.SourceType;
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
@Table(name = "sources")
public class SourceEntity {

    @Id
    private UUID id;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(name = "workflow_run_id")
    private UUID workflowRunId;

    @Column(name = "research_run_id")
    private UUID researchRunId;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String url;

    @Column(name = "canonical_url", columnDefinition = "TEXT")
    private String canonicalUrl;

    @Column(nullable = false, length = 255)
    private String domain;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 32)
    private SourceType sourceType;

    @Enumerated(EnumType.STRING)
    @Column(name = "acquisition_method", nullable = false, length = 32)
    private AcquisitionMethod acquisitionMethod;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private SourceStatus status;

    @Column(name = "http_status")
    private Integer httpStatus;

    @Column(name = "content_type", length = 255)
    private String contentType;

    @Column(name = "content_hash", length = 128)
    private String contentHash;

    @Column(columnDefinition = "TEXT")
    private String title;

    @Column(name = "text_excerpt", columnDefinition = "TEXT")
    private String textExcerpt;

    @Column(name = "metadata_json", columnDefinition = "TEXT")
    private String metadataJson;

    @Column(name = "failure_reason", columnDefinition = "TEXT")
    private String failureReason;

    @Column(name = "discovered_at", nullable = false)
    private Instant discoveredAt;

    @Column(name = "retrieved_at")
    private Instant retrievedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected SourceEntity() {
    }

    public SourceEntity(
            UUID id,
            UUID ownerId,
            UUID workflowRunId,
            UUID researchRunId,
            String url,
            String domain,
            SourceType sourceType,
            AcquisitionMethod acquisitionMethod,
            SourceStatus status,
            Instant discoveredAt) {
        this.id = id;
        this.ownerId = ownerId;
        this.workflowRunId = workflowRunId;
        this.researchRunId = researchRunId;
        this.url = url;
        this.domain = domain;
        this.sourceType = sourceType;
        this.acquisitionMethod = acquisitionMethod;
        this.status = status;
        this.discoveredAt = discoveredAt;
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

    public UUID getWorkflowRunId() {
        return workflowRunId;
    }

    public UUID getResearchRunId() {
        return researchRunId;
    }

    public String getUrl() {
        return url;
    }

    public String getCanonicalUrl() {
        return canonicalUrl;
    }

    public void setCanonicalUrl(String canonicalUrl) {
        this.canonicalUrl = canonicalUrl;
    }

    public String getDomain() {
        return domain;
    }

    public SourceType getSourceType() {
        return sourceType;
    }

    public AcquisitionMethod getAcquisitionMethod() {
        return acquisitionMethod;
    }

    public void setAcquisitionMethod(AcquisitionMethod acquisitionMethod) {
        this.acquisitionMethod = acquisitionMethod;
    }

    public SourceStatus getStatus() {
        return status;
    }

    public void setStatus(SourceStatus status) {
        this.status = status;
    }

    public Integer getHttpStatus() {
        return httpStatus;
    }

    public void setHttpStatus(Integer httpStatus) {
        this.httpStatus = httpStatus;
    }

    public String getContentType() {
        return contentType;
    }

    public void setContentType(String contentType) {
        this.contentType = contentType;
    }

    public String getContentHash() {
        return contentHash;
    }

    public void setContentHash(String contentHash) {
        this.contentHash = contentHash;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getTextExcerpt() {
        return textExcerpt;
    }

    public void setTextExcerpt(String textExcerpt) {
        this.textExcerpt = textExcerpt;
    }

    public String getMetadataJson() {
        return metadataJson;
    }

    public void setMetadataJson(String metadataJson) {
        this.metadataJson = metadataJson;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public void setFailureReason(String failureReason) {
        this.failureReason = failureReason;
    }

    public Instant getDiscoveredAt() {
        return discoveredAt;
    }

    public Instant getRetrievedAt() {
        return retrievedAt;
    }

    public void setRetrievedAt(Instant retrievedAt) {
        this.retrievedAt = retrievedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
