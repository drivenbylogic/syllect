package com.syllect.intelligence.platform.evidence;

import com.syllect.intelligence.application.BadRequestException;
import com.syllect.intelligence.application.ResourceNotFoundException;
import com.syllect.intelligence.infrastructure.persistence.ClaimEntity;
import com.syllect.intelligence.infrastructure.persistence.ClaimEvidenceEntity;
import com.syllect.intelligence.infrastructure.persistence.ClaimEvidenceRepository;
import com.syllect.intelligence.infrastructure.persistence.ClaimRepository;
import com.syllect.intelligence.infrastructure.persistence.DocumentEntity;
import com.syllect.intelligence.infrastructure.persistence.DocumentRepository;
import com.syllect.intelligence.infrastructure.persistence.EvidenceEntity;
import com.syllect.intelligence.infrastructure.persistence.EvidenceRepository;
import com.syllect.intelligence.infrastructure.persistence.SourceEntity;
import com.syllect.intelligence.infrastructure.persistence.SourceRepository;
import com.syllect.intelligence.platform.entity.EntityService;
import java.time.Instant;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ClaimService {

    private final ClaimRepository claimRepository;
    private final EvidenceRepository evidenceRepository;
    private final ClaimEvidenceRepository claimEvidenceRepository;
    private final SourceRepository sourceRepository;
    private final DocumentRepository documentRepository;
    private final EntityService entityService;

    public ClaimService(
            ClaimRepository claimRepository,
            EvidenceRepository evidenceRepository,
            ClaimEvidenceRepository claimEvidenceRepository,
            SourceRepository sourceRepository,
            DocumentRepository documentRepository,
            EntityService entityService) {
        this.claimRepository = claimRepository;
        this.evidenceRepository = evidenceRepository;
        this.claimEvidenceRepository = claimEvidenceRepository;
        this.sourceRepository = sourceRepository;
        this.documentRepository = documentRepository;
        this.entityService = entityService;
    }

    @Transactional
    public EvidenceEntity createEvidence(
            UUID ownerId,
            UUID sourceId,
            UUID documentId,
            String sourceUrl,
            String locator,
            String excerpt,
            ExtractionMethod extractionMethod,
            Instant retrievedAt) {
        String effectiveUrl = sourceUrl;
        String contentHash = null;
        Instant effectiveRetrieved = retrievedAt != null ? retrievedAt : Instant.now();

        if (sourceId != null) {
            SourceEntity source = sourceRepository.findByIdAndOwnerId(sourceId, ownerId)
                    .orElseThrow(() -> new ResourceNotFoundException("Source not found"));
            if (effectiveUrl == null || effectiveUrl.isBlank()) {
                effectiveUrl = source.getUrl();
            }
            contentHash = source.getContentHash();
            if (source.getRetrievedAt() != null && retrievedAt == null) {
                effectiveRetrieved = source.getRetrievedAt();
            }
        }
        if (documentId != null) {
            DocumentEntity doc = documentRepository.findByIdAndOwnerId(documentId, ownerId)
                    .orElseThrow(() -> new ResourceNotFoundException("Document not found"));
            if (doc.getContentHash() != null) {
                contentHash = doc.getContentHash();
            }
        }

        return evidenceRepository.save(new EvidenceEntity(
                UUID.randomUUID(),
                ownerId,
                sourceId,
                documentId,
                effectiveUrl,
                contentHash,
                locator != null ? locator.trim() : null,
                excerpt.trim(),
                extractionMethod != null ? extractionMethod : ExtractionMethod.MANUAL,
                effectiveRetrieved
        ));
    }

    @Transactional
    public ClaimEntity createClaim(
            UUID ownerId,
            UUID entityId,
            String predicate,
            String value,
            ProvenanceType provenanceType,
            Instant observedAt,
            Instant freshUntil,
            List<UUID> evidenceIds,
            EvidenceStance stance) {
        entityService.getOwned(entityId, ownerId);

        ProvenanceType effectiveProvenance = provenanceType != null ? provenanceType : ProvenanceType.SOURCE_BACKED;
        List<UUID> safeEvidenceIds = evidenceIds != null ? evidenceIds : List.of();
        if (effectiveProvenance == ProvenanceType.SOURCE_BACKED && safeEvidenceIds.isEmpty()) {
            throw new BadRequestException(
                    "Source-backed claims require at least one linked evidence record");
        }

        String normPredicate = predicate.trim().toLowerCase(Locale.ROOT);
        String normValue = value.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        double initialConfidence = switch (effectiveProvenance) {
            case SOURCE_BACKED -> 0.65;
            case USER_PROVIDED -> 0.70;
            case INFERRED -> 0.45;
        };

        ClaimEntity claim = claimRepository.save(new ClaimEntity(
                UUID.randomUUID(),
                ownerId,
                entityId,
                normPredicate,
                value.trim(),
                normValue,
                effectiveProvenance,
                VerificationStatus.UNVERIFIED,
                initialConfidence,
                observedAt != null ? observedAt : Instant.now(),
                freshUntil
        ));

        EvidenceStance effectiveStance = stance != null ? stance : EvidenceStance.SUPPORTING;
        for (UUID evId : safeEvidenceIds) {
            EvidenceEntity ev = evidenceRepository.findByIdAndOwnerId(evId, ownerId)
                    .orElseThrow(() -> new ResourceNotFoundException("Evidence not found: " + evId));
            if (!claimEvidenceRepository.existsByClaimIdAndEvidenceId(claim.getId(), ev.getId())) {
                claimEvidenceRepository.save(new ClaimEvidenceEntity(
                        UUID.randomUUID(), claim.getId(), ev.getId(), effectiveStance));
            }
        }

        verifyPredicate(ownerId, entityId, normPredicate);
        return claimRepository.findById(claim.getId()).orElseThrow();
    }

    @Transactional
    public ClaimEntity attachEvidence(UUID ownerId, UUID claimId, UUID evidenceId, EvidenceStance stance) {
        ClaimEntity claim = claimRepository.findByIdAndOwnerId(claimId, ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("Claim not found"));
        EvidenceEntity ev = evidenceRepository.findByIdAndOwnerId(evidenceId, ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("Evidence not found"));

        if (!claimEvidenceRepository.existsByClaimIdAndEvidenceId(claim.getId(), ev.getId())) {
            claimEvidenceRepository.save(new ClaimEvidenceEntity(
                    UUID.randomUUID(),
                    claim.getId(),
                    ev.getId(),
                    stance != null ? stance : EvidenceStance.SUPPORTING
            ));
        }

        verifyPredicate(ownerId, claim.getEntityId(), claim.getPredicate());
        return claimRepository.findById(claim.getId()).orElseThrow();
    }

    @Transactional
    public List<ClaimEntity> verifyEntityClaims(UUID ownerId, UUID entityId) {
        entityService.getOwned(entityId, ownerId);
        List<ClaimEntity> all = claimRepository.findByEntityIdAndOwnerIdOrderByCreatedAtDesc(entityId, ownerId);
        Set<String> predicates = new HashSet<>();
        for (ClaimEntity c : all) {
            predicates.add(c.getPredicate());
        }
        for (String predicate : predicates) {
            verifyPredicate(ownerId, entityId, predicate);
        }
        return claimRepository.findByEntityIdAndOwnerIdOrderByCreatedAtDesc(entityId, ownerId);
    }

    @Transactional
    public void refreshSourceEvidence(UUID ownerId, UUID sourceId, String newContentHash, Instant newRetrievedAt) {
        List<EvidenceEntity> evList = evidenceRepository.findByOwnerIdAndSourceId(ownerId, sourceId);
        Set<UUID> affectedClaimIds = new HashSet<>();
        for (EvidenceEntity ev : evList) {
            ev.setContentHash(newContentHash);
            ev.setRetrievedAt(newRetrievedAt != null ? newRetrievedAt : Instant.now());
            evidenceRepository.save(ev);
            for (ClaimEvidenceEntity link : claimEvidenceRepository.findByEvidenceId(ev.getId())) {
                affectedClaimIds.add(link.getClaimId());
            }
        }
        for (UUID claimId : affectedClaimIds) {
            claimRepository.findById(claimId).ifPresent(c ->
                    verifyPredicate(ownerId, c.getEntityId(), c.getPredicate()));
        }
    }

    @Transactional(readOnly = true)
    public List<ClaimEntity> listClaimsForEntity(UUID ownerId, UUID entityId) {
        entityService.getOwned(entityId, ownerId);
        return claimRepository.findByEntityIdAndOwnerIdOrderByCreatedAtDesc(entityId, ownerId);
    }

    @Transactional(readOnly = true)
    public List<EvidenceLinkView> getEvidenceForClaim(UUID claimId, UUID ownerId) {
        List<ClaimEvidenceEntity> links = claimEvidenceRepository.findByClaimId(claimId);
        return links.stream()
                .map(link -> {
                    EvidenceEntity ev = evidenceRepository.findByIdAndOwnerId(link.getEvidenceId(), ownerId)
                            .orElse(null);
                    return ev != null ? new EvidenceLinkView(link.getStance(), ev) : null;
                })
                .filter(java.util.Objects::nonNull)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<EvidenceEntity> listEvidence(UUID ownerId) {
        return evidenceRepository.findByOwnerIdOrderByCreatedAtDesc(ownerId);
    }

    private void verifyPredicate(UUID ownerId, UUID entityId, String predicate) {
        List<ClaimEntity> claims = claimRepository.findByEntityIdAndOwnerIdAndPredicate(entityId, ownerId, predicate);
        Set<String> distinctValues = new HashSet<>();
        for (ClaimEntity c : claims) {
            if (c.getProvenanceType() != ProvenanceType.INFERRED) {
                distinctValues.add(c.getNormalizedValue());
            }
        }
        boolean hasValueConflict = distinctValues.size() > 1;
        Instant now = Instant.now();

        for (ClaimEntity claim : claims) {
            List<ClaimEvidenceEntity> links = claimEvidenceRepository.findByClaimId(claim.getId());
            boolean hasContradictingEvidence = links.stream()
                    .anyMatch(l -> l.getStance() == EvidenceStance.CONTRADICTING);

            // Deduplicate supporting evidence by sourceId and contentHash so repeated copies of one source
            // do not inflate independent confirmation.
            Map<String, EvidenceEntity> independentSources = new LinkedHashMap<>();
            for (ClaimEvidenceEntity link : links) {
                if (link.getStance() != EvidenceStance.SUPPORTING) {
                    continue;
                }
                EvidenceEntity ev = evidenceRepository.findById(link.getEvidenceId()).orElse(null);
                if (ev == null) {
                    continue;
                }
                String dedupeKey = independenceKey(ev);
                independentSources.putIfAbsent(dedupeKey, ev);
            }

            int independentCount = independentSources.size();
            boolean isStale = claim.getFreshUntil() != null && claim.getFreshUntil().isBefore(now);

            if (hasValueConflict || hasContradictingEvidence) {
                claim.setVerificationStatus(VerificationStatus.CONTRADICTED);
                claim.setConfidence(Math.max(0.25, claim.getConfidence() - 0.25));
            } else if (isStale) {
                claim.setVerificationStatus(VerificationStatus.STALE);
                claim.setConfidence(Math.min(claim.getConfidence(), 0.50));
            } else if (claim.getProvenanceType() == ProvenanceType.SOURCE_BACKED && independentCount >= 2) {
                claim.setVerificationStatus(VerificationStatus.VERIFIED);
                claim.setConfidence(Math.min(0.98, 0.75 + (independentCount * 0.08)));
            } else {
                claim.setVerificationStatus(VerificationStatus.UNVERIFIED);
                if (claim.getProvenanceType() == ProvenanceType.SOURCE_BACKED) {
                    claim.setConfidence(independentCount == 1 ? 0.65 : 0.40);
                }
            }
            claimRepository.save(claim);
        }
    }

    private String independenceKey(EvidenceEntity ev) {
        if (ev.getContentHash() != null && !ev.getContentHash().isBlank()) {
            return "hash:" + ev.getContentHash();
        }
        if (ev.getSourceId() != null) {
            return "src:" + ev.getSourceId();
        }
        if (ev.getSourceUrl() != null && !ev.getSourceUrl().isBlank()) {
            return "url:" + ev.getSourceUrl();
        }
        return "ev:" + ev.getId();
    }

    public record EvidenceLinkView(EvidenceStance stance, EvidenceEntity evidence) {
    }
}
