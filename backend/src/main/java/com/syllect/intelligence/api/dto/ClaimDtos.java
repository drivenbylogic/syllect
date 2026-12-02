package com.syllect.intelligence.api.dto;

import com.syllect.intelligence.infrastructure.persistence.ClaimEntity;
import com.syllect.intelligence.infrastructure.persistence.EvidenceEntity;
import com.syllect.intelligence.platform.evidence.ClaimService.EvidenceLinkView;
import com.syllect.intelligence.platform.evidence.EvidenceStance;
import com.syllect.intelligence.platform.evidence.ExtractionMethod;
import com.syllect.intelligence.platform.evidence.ProvenanceType;
import com.syllect.intelligence.platform.evidence.VerificationStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class ClaimDtos {

    private ClaimDtos() {
    }

    public record CreateEvidenceRequest(
            UUID sourceId,
            UUID documentId,
            String sourceUrl,
            @Size(max = 255) String locator,
            @NotBlank @Size(max = 4000) String excerpt,
            ExtractionMethod extractionMethod,
            Instant retrievedAt) {
    }

    public record CreateClaimRequest(
            @NotBlank @Size(max = 120) String predicate,
            @NotBlank @Size(max = 2000) String value,
            ProvenanceType provenanceType,
            Instant observedAt,
            Instant freshUntil,
            List<UUID> evidenceIds,
            EvidenceStance stance) {
    }

    public record AttachEvidenceRequest(
            @NotNull UUID evidenceId,
            EvidenceStance stance) {
    }

    public record EvidenceResponse(
            UUID id,
            UUID sourceId,
            UUID documentId,
            String sourceUrl,
            String contentHash,
            String locator,
            String excerpt,
            ExtractionMethod extractionMethod,
            Instant retrievedAt,
            Instant createdAt) {

        public static EvidenceResponse from(EvidenceEntity e) {
            return new EvidenceResponse(
                    e.getId(),
                    e.getSourceId(),
                    e.getDocumentId(),
                    e.getSourceUrl(),
                    e.getContentHash(),
                    e.getLocator(),
                    e.getExcerpt(),
                    e.getExtractionMethod(),
                    e.getRetrievedAt(),
                    e.getCreatedAt()
            );
        }
    }

    public record LinkedEvidenceResponse(
            EvidenceStance stance,
            EvidenceResponse evidence) {

        public static LinkedEvidenceResponse from(EvidenceLinkView view) {
            return new LinkedEvidenceResponse(view.stance(), EvidenceResponse.from(view.evidence()));
        }
    }

    public record ClaimResponse(
            UUID id,
            UUID entityId,
            String predicate,
            String value,
            ProvenanceType provenanceType,
            VerificationStatus verificationStatus,
            double confidence,
            Instant observedAt,
            Instant freshUntil,
            Instant createdAt,
            Instant updatedAt,
            List<LinkedEvidenceResponse> evidence) {

        public static ClaimResponse from(ClaimEntity c, List<EvidenceLinkView> evidenceLinks) {
            return new ClaimResponse(
                    c.getId(),
                    c.getEntityId(),
                    c.getPredicate(),
                    c.getClaimValue(),
                    c.getProvenanceType(),
                    c.getVerificationStatus(),
                    c.getConfidence(),
                    c.getObservedAt(),
                    c.getFreshUntil(),
                    c.getCreatedAt(),
                    c.getUpdatedAt(),
                    evidenceLinks.stream().map(LinkedEvidenceResponse::from).toList()
            );
        }
    }
}
