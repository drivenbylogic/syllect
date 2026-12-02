package com.syllect.intelligence.acquisition.document;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.syllect.intelligence.infrastructure.persistence.DocumentEntity;
import com.syllect.intelligence.infrastructure.persistence.DocumentRepository;
import com.syllect.intelligence.infrastructure.persistence.DocumentSectionEntity;
import com.syllect.intelligence.infrastructure.persistence.DocumentSectionRepository;
import com.syllect.intelligence.infrastructure.persistence.WorkflowRunEntity;
import com.syllect.intelligence.infrastructure.persistence.WorkflowRunRepository;
import com.syllect.intelligence.platform.capability.CapabilityContext;
import com.syllect.intelligence.platform.capability.CapabilityDescriptor;
import com.syllect.intelligence.platform.capability.CapabilityExecutionException;
import com.syllect.intelligence.platform.capability.CapabilityField;
import com.syllect.intelligence.platform.capability.CapabilityField.FieldType;
import com.syllect.intelligence.platform.capability.CapabilityHandler;
import com.syllect.intelligence.platform.capability.CapabilityResult;
import com.syllect.intelligence.platform.source.DocumentStatus;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class ExtractStructuredCapability implements CapabilityHandler {

    private static final CapabilityDescriptor DESCRIPTOR = new CapabilityDescriptor(
            "processing.extract",
            "1.0.0",
            "Runs deterministic structured extraction with schema validation on a processed document.",
            List.of(
                    new CapabilityField("documentId", FieldType.STRING, false,
                            "Document UUID (optional if an upstream processing.document node provides documentId)"),
                    new CapabilityField("schema", FieldType.STRING, false,
                            "Target extraction schema: general or organization-profile")
            ),
            List.of(
                    new CapabilityField("documentId", FieldType.STRING, true, "Processed document UUID"),
                    new CapabilityField("extracted", FieldType.OBJECT, true, "Validated structured output")
            ),
            20,
            0
    );

    private final DocumentRepository documentRepository;
    private final DocumentSectionRepository sectionRepository;
    private final WorkflowRunRepository workflowRunRepository;
    private final DeterministicStructuredExtractor extractor;
    private final ObjectMapper objectMapper;

    public ExtractStructuredCapability(
            DocumentRepository documentRepository,
            DocumentSectionRepository sectionRepository,
            WorkflowRunRepository workflowRunRepository,
            DeterministicStructuredExtractor extractor,
            ObjectMapper objectMapper) {
        this.documentRepository = documentRepository;
        this.sectionRepository = sectionRepository;
        this.workflowRunRepository = workflowRunRepository;
        this.extractor = extractor;
        this.objectMapper = objectMapper;
    }

    @Override
    public CapabilityDescriptor descriptor() {
        return DESCRIPTOR;
    }

    @Override
    @Transactional
    public CapabilityResult execute(Map<String, Object> params, CapabilityContext context) {
        String docIdStr = resolveDocumentId(params, context);
        UUID docId;
        try {
            docId = UUID.fromString(docIdStr);
        } catch (IllegalArgumentException e) {
            throw new CapabilityExecutionException("Invalid documentId UUID: " + docIdStr, false, e);
        }

        WorkflowRunEntity wf = workflowRunRepository.findById(context.getWorkflowRunId()).orElseThrow();
        DocumentEntity doc = documentRepository.findByIdAndOwnerId(docId, wf.getOwnerId())
                .orElseThrow(() -> new CapabilityExecutionException("Document not found: " + docId, false));

        if (doc.getStatus() != DocumentStatus.PROCESSED) {
            throw new CapabilityExecutionException(
                    "Cannot extract from document with status " + doc.getStatus(), false);
        }

        String schema = params.get("schema") instanceof String s ? s : "general";
        List<DocumentSectionEntity> sections = sectionRepository.findByDocumentIdOrderBySectionIndexAsc(doc.getId());
        Map<String, Object> extracted = extractor.extract(doc, sections, schema);

        try {
            doc.setExtractedDataJson(objectMapper.writeValueAsString(extracted));
            documentRepository.save(doc);
        } catch (Exception e) {
            throw new CapabilityExecutionException("Failed to serialize extracted output", false, e);
        }

        context.log("Extracted structured fields for document " + doc.getId());
        return new CapabilityResult(Map.of(
                "documentId", doc.getId().toString(),
                "extracted", extracted
        ));
    }

    private String resolveDocumentId(Map<String, Object> params, CapabilityContext context) {
        Object explicit = params.get("documentId");
        if (explicit instanceof String s && !s.isBlank()) {
            return s.trim();
        }
        for (Map<String, Object> upstream : context.getUpstreamOutputs().values()) {
            Object id = upstream.get("documentId");
            if (id instanceof String s && !s.isBlank()) {
                return s.trim();
            }
        }
        throw new CapabilityExecutionException("documentId parameter or upstream documentId output is required", false);
    }
}
