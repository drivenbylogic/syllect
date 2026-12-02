package com.syllect.intelligence.platform.entity;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.syllect.intelligence.application.BadRequestException;
import com.syllect.intelligence.application.ResourceNotFoundException;
import com.syllect.intelligence.infrastructure.persistence.ClaimEntity;
import com.syllect.intelligence.infrastructure.persistence.ClaimRepository;
import com.syllect.intelligence.infrastructure.persistence.EntityAliasEntity;
import com.syllect.intelligence.infrastructure.persistence.EntityAliasRepository;
import com.syllect.intelligence.infrastructure.persistence.EntityIdentifierEntity;
import com.syllect.intelligence.infrastructure.persistence.EntityIdentifierRepository;
import com.syllect.intelligence.infrastructure.persistence.EntityMergeCandidateEntity;
import com.syllect.intelligence.infrastructure.persistence.EntityMergeCandidateRepository;
import com.syllect.intelligence.infrastructure.persistence.EntityMergeHistoryEntity;
import com.syllect.intelligence.infrastructure.persistence.EntityMergeHistoryRepository;
import com.syllect.intelligence.infrastructure.persistence.EntityRecord;
import com.syllect.intelligence.infrastructure.persistence.EntityRelationshipEntity;
import com.syllect.intelligence.infrastructure.persistence.EntityRelationshipRepository;
import com.syllect.intelligence.infrastructure.persistence.EntityRepository;
import com.syllect.intelligence.platform.entity.DeterministicEntityMatcher.MatchScore;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EntityService {

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};

    private final EntityRepository entityRepository;
    private final EntityAliasRepository aliasRepository;
    private final EntityIdentifierRepository identifierRepository;
    private final EntityRelationshipRepository relationshipRepository;
    private final EntityMergeCandidateRepository candidateRepository;
    private final EntityMergeHistoryRepository mergeHistoryRepository;
    private final ClaimRepository claimRepository;
    private final EntityNameNormalizer normalizer;
    private final DeterministicEntityMatcher matcher;
    private final ObjectMapper objectMapper;

    public EntityService(
            EntityRepository entityRepository,
            EntityAliasRepository aliasRepository,
            EntityIdentifierRepository identifierRepository,
            EntityRelationshipRepository relationshipRepository,
            EntityMergeCandidateRepository candidateRepository,
            EntityMergeHistoryRepository mergeHistoryRepository,
            ClaimRepository claimRepository,
            EntityNameNormalizer normalizer,
            DeterministicEntityMatcher matcher,
            ObjectMapper objectMapper) {
        this.entityRepository = entityRepository;
        this.aliasRepository = aliasRepository;
        this.identifierRepository = identifierRepository;
        this.relationshipRepository = relationshipRepository;
        this.candidateRepository = candidateRepository;
        this.mergeHistoryRepository = mergeHistoryRepository;
        this.claimRepository = claimRepository;
        this.normalizer = normalizer;
        this.matcher = matcher;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public EntityRecord createEntity(
            UUID ownerId,
            String canonicalName,
            String primaryDomain,
            String locationHint,
            List<String> aliases,
            Map<String, String> identifiers,
            UUID sourceId) {
        String normalizedName = normalizer.normalizeName(canonicalName);
        if (normalizedName.isBlank()) {
            throw new BadRequestException("Entity canonicalName must not be blank");
        }
        String normalizedDomain = normalizer.normalizeDomain(primaryDomain);

        EntityRecord created = entityRepository.save(new EntityRecord(
                UUID.randomUUID(),
                ownerId,
                EntityType.ORGANIZATION,
                canonicalName.trim(),
                normalizedName,
                normalizedDomain,
                locationHint != null && !locationHint.isBlank() ? locationHint.trim() : null
        ));

        if (aliases != null) {
            for (String alias : aliases) {
                if (alias != null && !alias.isBlank()) {
                    aliasRepository.save(new EntityAliasEntity(
                            UUID.randomUUID(),
                            created.getId(),
                            alias.trim(),
                            normalizer.normalizeName(alias),
                            sourceId
                    ));
                }
            }
        }

        List<EntityIdentifierEntity> createdIds = new ArrayList<>();
        if (normalizedDomain != null) {
            createdIds.add(identifierRepository.save(new EntityIdentifierEntity(
                    UUID.randomUUID(), created.getId(), "DOMAIN", normalizedDomain, normalizedDomain)));
        }
        if (identifiers != null) {
            for (Map.Entry<String, String> entry : identifiers.entrySet()) {
                if (entry.getKey() != null && !entry.getKey().isBlank()
                        && entry.getValue() != null && !entry.getValue().isBlank()) {
                    String type = entry.getKey().trim().toUpperCase(Locale.ROOT);
                    String val = entry.getValue().trim();
                    String norm = val.toLowerCase(Locale.ROOT);
                    if (!identifierRepository.existsByEntityIdAndIdTypeAndNormalizedValue(created.getId(), type, norm)) {
                        createdIds.add(identifierRepository.save(new EntityIdentifierEntity(
                                UUID.randomUUID(), created.getId(), type, val, norm)));
                    }
                }
            }
        }

        // Detect potential duplicate candidates among active entities
        List<EntityRecord> activeEntities = entityRepository.findByOwnerIdAndStatus(ownerId, EntityStatus.ACTIVE);
        for (EntityRecord existing : activeEntities) {
            if (existing.getId().equals(created.getId())) {
                continue;
            }
            MatchScore match = matcher.score(
                    created,
                    createdIds,
                    existing,
                    aliasRepository.findByEntityId(existing.getId()),
                    identifierRepository.findByEntityId(existing.getId())
            );
            if (match.score() >= DeterministicEntityMatcher.CANDIDATE_THRESHOLD) {
                candidateRepository.save(new EntityMergeCandidateEntity(
                        UUID.randomUUID(),
                        ownerId,
                        created.getId(),
                        existing.getId(),
                        match.score(),
                        toJson(match.reasons())
                ));
            }
        }

        return created;
    }

    @Transactional(readOnly = true)
    public Page<EntityRecord> listActive(UUID ownerId, Pageable pageable) {
        return entityRepository.findByOwnerIdAndStatus(ownerId, EntityStatus.ACTIVE, pageable);
    }

    @Transactional(readOnly = true)
    public EntityRecord getOwned(UUID entityId, UUID ownerId) {
        return entityRepository.findByIdAndOwnerId(entityId, ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("Entity not found"));
    }

    @Transactional(readOnly = true)
    public List<EntityAliasEntity> getAliases(UUID entityId) {
        return aliasRepository.findByEntityId(entityId);
    }

    @Transactional(readOnly = true)
    public List<EntityIdentifierEntity> getIdentifiers(UUID entityId) {
        return identifierRepository.findByEntityId(entityId);
    }

    @Transactional(readOnly = true)
    public List<EntityRelationshipEntity> getRelationships(UUID entityId, UUID ownerId) {
        return relationshipRepository.findByOwnerIdAndFromEntityIdOrOwnerIdAndToEntityId(
                ownerId, entityId, ownerId, entityId);
    }

    @Transactional
    public EntityRelationshipEntity addRelationship(
            UUID ownerId,
            UUID fromEntityId,
            UUID toEntityId,
            String relationshipType,
            UUID sourceId,
            double confidence) {
        if (fromEntityId.equals(toEntityId)) {
            throw new BadRequestException("Entity cannot have a relationship with itself");
        }
        getOwned(fromEntityId, ownerId);
        getOwned(toEntityId, ownerId);
        return relationshipRepository.save(new EntityRelationshipEntity(
                UUID.randomUUID(),
                ownerId,
                fromEntityId,
                toEntityId,
                relationshipType.trim().toUpperCase(Locale.ROOT),
                sourceId,
                Math.max(0.0, Math.min(1.0, confidence))
        ));
    }

    @Transactional(readOnly = true)
    public List<EntityMergeCandidateEntity> listPendingCandidates(UUID ownerId) {
        return candidateRepository.findByOwnerIdAndStatusOrderByMatchScoreDesc(
                ownerId, MergeCandidateStatus.PENDING_REVIEW);
    }

    @Transactional
    public void rejectCandidate(UUID ownerId, UUID candidateId) {
        EntityMergeCandidateEntity candidate = candidateRepository.findByIdAndOwnerId(candidateId, ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("Merge candidate not found"));
        candidate.setStatus(MergeCandidateStatus.REJECTED);
        candidateRepository.save(candidate);
    }

    @Transactional
    public EntityMergeHistoryEntity mergeEntities(
            UUID ownerId, UUID sourceEntityId, UUID targetEntityId, String reason) {
        if (sourceEntityId.equals(targetEntityId)) {
            throw new BadRequestException("Cannot merge an entity into itself");
        }
        EntityRecord source = getOwned(sourceEntityId, ownerId);
        EntityRecord target = getOwned(targetEntityId, ownerId);

        if (source.getStatus() != EntityStatus.ACTIVE || target.getStatus() != EntityStatus.ACTIVE) {
            throw new BadRequestException("Both source and target entities must be ACTIVE to merge");
        }

        List<UUID> movedAliasIds = new ArrayList<>();
        for (EntityAliasEntity alias : aliasRepository.findByEntityId(source.getId())) {
            alias.setEntityId(target.getId());
            aliasRepository.save(alias);
            movedAliasIds.add(alias.getId());
        }

        // Preserve source canonical name as an alias on target
        EntityAliasEntity canonicalAlias = aliasRepository.save(new EntityAliasEntity(
                UUID.randomUUID(),
                target.getId(),
                source.getCanonicalName(),
                source.getNormalizedName(),
                null
        ));

        for (EntityIdentifierEntity id : identifierRepository.findByEntityId(source.getId())) {
            if (!identifierRepository.existsByEntityIdAndIdTypeAndNormalizedValue(
                    target.getId(), id.getIdType(), id.getNormalizedValue())) {
                id.setEntityId(target.getId());
                identifierRepository.save(id);
            }
        }

        List<UUID> movedClaimIds = new ArrayList<>();
        for (ClaimEntity claim : claimRepository.findByEntityIdAndOwnerIdOrderByCreatedAtDesc(source.getId(), ownerId)) {
            claim.setEntityId(target.getId());
            claimRepository.save(claim);
            movedClaimIds.add(claim.getId());
        }

        source.setStatus(EntityStatus.MERGED);
        source.setMergedIntoEntityId(target.getId());
        entityRepository.save(source);

        for (EntityMergeCandidateEntity c : candidateRepository.findByOwnerIdAndStatusOrderByMatchScoreDesc(
                ownerId, MergeCandidateStatus.PENDING_REVIEW)) {
            if ((c.getSourceEntityId().equals(source.getId()) && c.getTargetEntityId().equals(target.getId()))
                    || (c.getSourceEntityId().equals(target.getId()) && c.getTargetEntityId().equals(source.getId()))) {
                c.setStatus(MergeCandidateStatus.MERGED);
                candidateRepository.save(c);
            }
        }

        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("movedAliasIds", movedAliasIds.stream().map(UUID::toString).toList());
        snapshot.put("addedCanonicalAliasId", canonicalAlias.getId().toString());
        snapshot.put("movedClaimIds", movedClaimIds.stream().map(UUID::toString).toList());

        return mergeHistoryRepository.save(new EntityMergeHistoryEntity(
                UUID.randomUUID(),
                ownerId,
                source.getId(),
                target.getId(),
                reason,
                toJson(snapshot)
        ));
    }

    @Transactional
    public EntityMergeHistoryEntity revertMerge(UUID ownerId, UUID mergeHistoryId) {
        EntityMergeHistoryEntity history = mergeHistoryRepository.findByIdAndOwnerId(mergeHistoryId, ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("Merge history record not found"));
        if (history.isReverted()) {
            throw new BadRequestException("Merge has already been reverted");
        }

        EntityRecord source = getOwned(history.getSourceEntityId(), ownerId);
        source.setStatus(EntityStatus.ACTIVE);
        source.setMergedIntoEntityId(null);
        entityRepository.save(source);

        Map<String, Object> snapshot = readMap(history.getSnapshotJson());
        if (snapshot.get("movedAliasIds") instanceof List<?> aliasIds) {
            for (Object idObj : aliasIds) {
                aliasRepository.findById(UUID.fromString(String.valueOf(idObj))).ifPresent(a -> {
                    a.setEntityId(source.getId());
                    aliasRepository.save(a);
                });
            }
        }
        if (snapshot.get("addedCanonicalAliasId") instanceof String addedId) {
            aliasRepository.deleteById(UUID.fromString(addedId));
        }
        if (snapshot.get("movedClaimIds") instanceof List<?> claimIds) {
            for (Object idObj : claimIds) {
                claimRepository.findById(UUID.fromString(String.valueOf(idObj))).ifPresent(c -> {
                    c.setEntityId(source.getId());
                    claimRepository.save(c);
                });
            }
        }

        history.setReverted(true);
        history.setRevertedAt(Instant.now());
        return mergeHistoryRepository.save(history);
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            return "{}";
        }
    }

    private Map<String, Object> readMap(String json) {
        try {
            return objectMapper.readValue(json, MAP_TYPE);
        } catch (Exception e) {
            return Map.of();
        }
    }
}
