package com.syllect.intelligence.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.syllect.intelligence.api.dto.DocumentDtos.DocumentDetailResponse;
import com.syllect.intelligence.api.dto.DocumentDtos.DocumentSummaryResponse;
import com.syllect.intelligence.api.dto.PageResponse;
import com.syllect.intelligence.api.security.SyllectUserPrincipal;
import com.syllect.intelligence.application.ResourceNotFoundException;
import com.syllect.intelligence.infrastructure.persistence.DocumentEntity;
import com.syllect.intelligence.infrastructure.persistence.DocumentRepository;
import com.syllect.intelligence.infrastructure.persistence.DocumentSectionEntity;
import com.syllect.intelligence.infrastructure.persistence.DocumentSectionRepository;
import com.syllect.intelligence.infrastructure.persistence.SourceRepository;
import com.syllect.intelligence.platform.source.DocumentStatus;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class DocumentController {

    private static final int MAX_PAGE_SIZE = 100;

    private final DocumentRepository documentRepository;
    private final DocumentSectionRepository sectionRepository;
    private final SourceRepository sourceRepository;
    private final ObjectMapper objectMapper;

    public DocumentController(
            DocumentRepository documentRepository,
            DocumentSectionRepository sectionRepository,
            SourceRepository sourceRepository,
            ObjectMapper objectMapper) {
        this.documentRepository = documentRepository;
        this.sectionRepository = sectionRepository;
        this.sourceRepository = sourceRepository;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/documents")
    public PageResponse<DocumentSummaryResponse> list(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @RequestParam(required = false) DocumentStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                Sort.by(Sort.Direction.DESC, "createdAt")
        );
        Page<DocumentEntity> result = status != null
                ? documentRepository.findByOwnerIdAndStatus(principal.getId(), status, pageable)
                : documentRepository.findByOwnerId(principal.getId(), pageable);
        return PageResponse.from(result, DocumentSummaryResponse::from);
    }

    @GetMapping("/documents/{documentId}")
    public DocumentDetailResponse get(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @PathVariable UUID documentId) {
        DocumentEntity entity = documentRepository.findByIdAndOwnerId(documentId, principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Document not found"));
        List<DocumentSectionEntity> sections = sectionRepository.findByDocumentIdOrderBySectionIndexAsc(entity.getId());
        return DocumentDetailResponse.from(entity, sections, objectMapper);
    }

    @GetMapping("/sources/{sourceId}/documents")
    public List<DocumentSummaryResponse> listBySource(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @PathVariable UUID sourceId) {
        sourceRepository.findByIdAndOwnerId(sourceId, principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Source not found"));
        return documentRepository.findBySourceIdAndOwnerIdOrderByCreatedAtDesc(sourceId, principal.getId())
                .stream()
                .map(DocumentSummaryResponse::from)
                .toList();
    }
}
