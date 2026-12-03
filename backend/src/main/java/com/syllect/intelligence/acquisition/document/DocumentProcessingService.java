package com.syllect.intelligence.acquisition.document;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.syllect.intelligence.acquisition.document.DocumentProcessor.ProcessedDocument;
import com.syllect.intelligence.acquisition.document.DocumentProcessor.SectionDraft;
import com.syllect.intelligence.acquisition.http.HttpAcquisitionClient;
import com.syllect.intelligence.acquisition.http.HttpFetchResult;
import com.syllect.intelligence.application.ResourceNotFoundException;
import com.syllect.intelligence.infrastructure.persistence.DocumentEntity;
import com.syllect.intelligence.infrastructure.persistence.DocumentRepository;
import com.syllect.intelligence.infrastructure.persistence.DocumentSectionEntity;
import com.syllect.intelligence.infrastructure.persistence.DocumentSectionRepository;
import com.syllect.intelligence.infrastructure.persistence.SourceEntity;
import com.syllect.intelligence.infrastructure.persistence.SourceRepository;
import com.syllect.intelligence.infrastructure.storage.ArtifactStorage;
import com.syllect.intelligence.platform.source.AcquisitionMethod;
import com.syllect.intelligence.platform.source.DocumentStatus;
import com.syllect.intelligence.platform.source.SourceStatus;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DocumentProcessingService {

    private final DocumentProcessor documentProcessor;
    private final HttpAcquisitionClient httpAcquisitionClient;
    private final SourceRepository sourceRepository;
    private final DocumentRepository documentRepository;
    private final DocumentSectionRepository sectionRepository;
    private final ArtifactStorage artifactStorage;
    private final ProcessingProperties properties;
    private final ObjectMapper objectMapper;

    public DocumentProcessingService(
            DocumentProcessor documentProcessor,
            HttpAcquisitionClient httpAcquisitionClient,
            SourceRepository sourceRepository,
            DocumentRepository documentRepository,
            DocumentSectionRepository sectionRepository,
            ArtifactStorage artifactStorage,
            ProcessingProperties properties,
            ObjectMapper objectMapper) {
        this.documentProcessor = documentProcessor;
        this.httpAcquisitionClient = httpAcquisitionClient;
        this.sourceRepository = sourceRepository;
        this.documentRepository = documentRepository;
        this.sectionRepository = sectionRepository;
        this.artifactStorage = artifactStorage;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public DocumentEntity fetchAndProcessSource(UUID ownerId, UUID workflowRunId, UUID sourceId) {
        SourceEntity source = sourceRepository.findByIdAndOwnerId(sourceId, ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("Source not found"));
        HttpFetchResult fetchResult = httpAcquisitionClient.fetch(workflowRunId, source.getUrl());
        source.setHttpStatus(fetchResult.statusCode());
        source.setContentType(fetchResult.contentType());
        source.setAcquisitionMethod(AcquisitionMethod.HTTP);
        source.setRetrievedAt(Instant.now());

        DocumentEntity doc = processBytes(
                ownerId,
                workflowRunId,
                source,
                fetchResult.body(),
                fetchResult.contentType(),
                fetchResult.finalUrl()
        );
        if (doc.getStatus() == DocumentStatus.PROCESSED) {
            source.setStatus(SourceStatus.ACQUIRED);
            source.setFailureReason(null);
        } else {
            source.setStatus(SourceStatus.FAILED);
            source.setFailureReason(doc.getFailureReason());
        }
        sourceRepository.save(source);
        return doc;
    }

    @Transactional
    public DocumentEntity processBytes(
            UUID ownerId,
            UUID workflowRunId,
            SourceEntity source,
            byte[] rawBytes,
            String declaredContentType,
            String baseUrl) {
        ProcessedDocument processed = documentProcessor.process(rawBytes, declaredContentType, baseUrl);
        UUID docId = UUID.randomUUID();

        DocumentEntity entity = new DocumentEntity(
                docId,
                ownerId,
                source.getId(),
                workflowRunId,
                processed.detectedMimeType(),
                properties.getProcessingVersion(),
                processed.status()
        );
        entity.setContentHash(sha256Hex(rawBytes));
        entity.setProcessedAt(Instant.now());

        if (processed.status() != DocumentStatus.PROCESSED) {
            entity.setFailureReason(processed.failureReason());
            return documentRepository.save(entity);
        }

        // Retention policy: avoid storing raw HTML; store binary artifacts (e.g., PDFs) behind ArtifactStorage
        boolean isHtml = processed.detectedMimeType().contains("html");
        if ((!isHtml && properties.isRetainBinaryArtifacts()) || (isHtml && properties.isRetainRawHtml())) {
            String key = ownerId + "/" + docId + ".bin";
            entity.setArtifactKey(artifactStorage.store(key, rawBytes));
        }

        entity.setTitle(processed.title().isBlank() ? source.getTitle() : processed.title());
        entity.setLanguage(processed.language());
        entity.setPageCount(processed.pageCount());
        entity.setSectionCount(processed.sections().size());
        entity.setNormalizedCharCount(processed.normalizedCharCount());
        entity.setNormalizedTextPreview(processed.preview());
        entity.setMetadataJson(toJson(processed.metadata()));
        entity.setLinksJson(toJson(processed.links()));

        DocumentEntity saved = documentRepository.save(entity);
        List<SectionDraft> drafts = processed.sections();
        for (int i = 0; i < drafts.size(); i++) {
            SectionDraft d = drafts.get(i);
            sectionRepository.save(new DocumentSectionEntity(
                    UUID.randomUUID(),
                    saved.getId(),
                    i,
                    d.heading(),
                    d.locator(),
                    d.normalizedText()
            ));
        }
        return saved;
    }

    private String sha256Hex(byte[] bytes) {
        if (bytes == null) {
            return "";
        }
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (Exception e) {
            return "";
        }
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            return "{}";
        }
    }
}
