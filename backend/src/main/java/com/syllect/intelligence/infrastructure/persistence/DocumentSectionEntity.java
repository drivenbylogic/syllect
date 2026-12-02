package com.syllect.intelligence.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "document_sections")
public class DocumentSectionEntity {

    @Id
    private UUID id;

    @Column(name = "document_id", nullable = false)
    private UUID documentId;

    @Column(name = "section_index", nullable = false)
    private int sectionIndex;

    @Column(columnDefinition = "TEXT")
    private String heading;

    @Column(nullable = false, length = 255)
    private String locator;

    @Column(name = "normalized_text", nullable = false, columnDefinition = "TEXT")
    private String normalizedText;

    @Column(name = "char_count", nullable = false)
    private int charCount;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected DocumentSectionEntity() {
    }

    public DocumentSectionEntity(
            UUID id,
            UUID documentId,
            int sectionIndex,
            String heading,
            String locator,
            String normalizedText) {
        this.id = id;
        this.documentId = documentId;
        this.sectionIndex = sectionIndex;
        this.heading = heading;
        this.locator = locator;
        this.normalizedText = normalizedText;
        this.charCount = normalizedText.length();
    }

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getDocumentId() {
        return documentId;
    }

    public int getSectionIndex() {
        return sectionIndex;
    }

    public String getHeading() {
        return heading;
    }

    public String getLocator() {
        return locator;
    }

    public String getNormalizedText() {
        return normalizedText;
    }

    public int getCharCount() {
        return charCount;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
