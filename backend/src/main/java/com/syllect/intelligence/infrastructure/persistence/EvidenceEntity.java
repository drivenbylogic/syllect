package com.syllect.intelligence.infrastructure.persistence;

import com.syllect.intelligence.platform.evidence.ExtractionMethod;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "evidence")
public class EvidenceEntity {

    @Id
    private UUID id;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(name = "source_id")
    private UUID sourceId;

    @Column(name = "document_id")
    private UUID documentId;

    @Column(name = "source_url", columnDefinition = "TEXT")
    private String sourceUrl;

    @Column(name = "content_hash", length = 128)
    private String contentHash;

    @Column(length = 255)
    private String locator;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String excerpt;

    @Enumerated(EnumType.STRING)
    @Column(name = "extraction_method", nullable = false, length = 64)
    private ExtractionMethod extractionMethod;

    @Column(name = "retrieved_at", nullable = false)
    private Instant retrievedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected EvidenceEntity() {
    }

    public EvidenceEntity(
            UUID id,
            UUID ownerId,
            UUID sourceId,
            UUID documentId,
            String sourceUrl,
            String contentHash,
            String locator,
            String excerpt,
            ExtractionMethod extractionMethod,
            Instant retrievedAt) {
        this.id = id;
        this.ownerId = ownerId;
        this.sourceId = sourceId;
        this.documentId = documentId;
        this.sourceUrl = sourceUrl;
        this.contentHash = contentHash;
        this.locator = locator;
        this.excerpt = excerpt;
        this.extractionMethod = extractionMethod;
        this.retrievedAt = retrievedAt;
    }

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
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

    public UUID getDocumentId() {
        return documentId;
    }

    public String getSourceUrl() {
        return sourceUrl;
    }

    public String getContentHash() {
        return contentHash;
    }

    public void setContentHash(String contentHash) {
        this.contentHash = contentHash;
    }

    public String getLocator() {
        return locator;
    }

    public String getExcerpt() {
        return excerpt;
    }

    public ExtractionMethod getExtractionMethod() {
        return extractionMethod;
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
}
