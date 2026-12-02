package com.syllect.intelligence.api.dto;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.syllect.intelligence.infrastructure.persistence.EntityAliasEntity;
import com.syllect.intelligence.infrastructure.persistence.EntityIdentifierEntity;
import com.syllect.intelligence.infrastructure.persistence.EntityMergeCandidateEntity;
import com.syllect.intelligence.infrastructure.persistence.EntityMergeHistoryEntity;
import com.syllect.intelligence.infrastructure.persistence.EntityRecord;
import com.syllect.intelligence.infrastructure.persistence.EntityRelationshipEntity;
import com.syllect.intelligence.platform.entity.EntityStatus;
import com.syllect.intelligence.platform.entity.EntityType;
import com.syllect.intelligence.platform.entity.MergeCandidateStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class EntityDtos {

    private static final TypeReference<List<String>> LIST_TYPE = new TypeReference<>() {};

    private EntityDtos() {
    }

    public record CreateEntityRequest(
            @NotBlank @Size(max = 255) String canonicalName,
            @Size(max = 255) String primaryDomain,
            @Size(max = 255) String locationHint,
            List<String> aliases,
            Map<String, String> identifiers,
            UUID sourceId) {
    }

    public record MergeEntitiesRequest(
            @NotNull UUID sourceEntityId,
            @NotNull UUID targetEntityId,
            @Size(max = 500) String reason) {
    }

    public record CreateRelationshipRequest(
            @NotNull UUID toEntityId,
            @NotBlank @Size(max = 64) String relationshipType,
            UUID sourceId,
            Double confidence) {
    }

    public record EntitySummaryResponse(
            UUID id,
            EntityType entityType,
            String canonicalName,
            String normalizedName,
            String primaryDomain,
            String locationHint,
            EntityStatus status,
            UUID mergedIntoEntityId,
            Instant createdAt,
            Instant updatedAt) {

        public static EntitySummaryResponse from(EntityRecord entity) {
            return new EntitySummaryResponse(
                    entity.getId(),
                    entity.getEntityType(),
                    entity.getCanonicalName(),
                    entity.getNormalizedName(),
                    entity.getPrimaryDomain(),
                    entity.getLocationHint(),
                    entity.getStatus(),
                    entity.getMergedIntoEntityId(),
                    entity.getCreatedAt(),
                    entity.getUpdatedAt()
            );
        }
    }

    public record AliasResponse(UUID id, String aliasName, String normalizedAlias, UUID sourceId) {
        public static AliasResponse from(EntityAliasEntity a) {
            return new AliasResponse(a.getId(), a.getAliasName(), a.getNormalizedAlias(), a.getSourceId());
        }
    }

    public record IdentifierResponse(UUID id, String idType, String idValue, String normalizedValue) {
        public static IdentifierResponse from(EntityIdentifierEntity i) {
            return new IdentifierResponse(i.getId(), i.getIdType(), i.getIdValue(), i.getNormalizedValue());
        }
    }

    public record RelationshipResponse(
            UUID id,
            UUID fromEntityId,
            UUID toEntityId,
            String relationshipType,
            UUID sourceId,
            double confidence,
            Instant createdAt) {

        public static RelationshipResponse from(EntityRelationshipEntity r) {
            return new RelationshipResponse(
                    r.getId(),
                    r.getFromEntityId(),
                    r.getToEntityId(),
                    r.getRelationshipType(),
                    r.getSourceId(),
                    r.getConfidence(),
                    r.getCreatedAt()
            );
        }
    }

    public record EntityDetailResponse(
            UUID id,
            EntityType entityType,
            String canonicalName,
            String normalizedName,
            String primaryDomain,
            String locationHint,
            EntityStatus status,
            UUID mergedIntoEntityId,
            Instant createdAt,
            Instant updatedAt,
            List<AliasResponse> aliases,
            List<IdentifierResponse> identifiers,
            List<RelationshipResponse> relationships) {

        public static EntityDetailResponse from(
                EntityRecord e,
                List<EntityAliasEntity> aliases,
                List<EntityIdentifierEntity> identifiers,
                List<EntityRelationshipEntity> relationships) {
            return new EntityDetailResponse(
                    e.getId(),
                    e.getEntityType(),
                    e.getCanonicalName(),
                    e.getNormalizedName(),
                    e.getPrimaryDomain(),
                    e.getLocationHint(),
                    e.getStatus(),
                    e.getMergedIntoEntityId(),
                    e.getCreatedAt(),
                    e.getUpdatedAt(),
                    aliases.stream().map(AliasResponse::from).toList(),
                    identifiers.stream().map(IdentifierResponse::from).toList(),
                    relationships.stream().map(RelationshipResponse::from).toList()
            );
        }
    }

    public record MergeCandidateResponse(
            UUID id,
            UUID sourceEntityId,
            UUID targetEntityId,
            double matchScore,
            List<String> matchReasons,
            MergeCandidateStatus status,
            Instant createdAt) {

        public static MergeCandidateResponse from(EntityMergeCandidateEntity c, ObjectMapper mapper) {
            return new MergeCandidateResponse(
                    c.getId(),
                    c.getSourceEntityId(),
                    c.getTargetEntityId(),
                    c.getMatchScore(),
                    readReasons(c.getMatchReasonsJson(), mapper),
                    c.getStatus(),
                    c.getCreatedAt()
            );
        }
    }

    public record MergeHistoryResponse(
            UUID id,
            UUID sourceEntityId,
            UUID targetEntityId,
            String reason,
            boolean reverted,
            Instant mergedAt,
            Instant revertedAt) {

        public static MergeHistoryResponse from(EntityMergeHistoryEntity h) {
            return new MergeHistoryResponse(
                    h.getId(),
                    h.getSourceEntityId(),
                    h.getTargetEntityId(),
                    h.getReason(),
                    h.isReverted(),
                    h.getMergedAt(),
                    h.getRevertedAt()
            );
        }
    }

    private static List<String> readReasons(String json, ObjectMapper mapper) {
        try {
            return mapper.readValue(json, LIST_TYPE);
        } catch (Exception e) {
            return List.of();
        }
    }
}
