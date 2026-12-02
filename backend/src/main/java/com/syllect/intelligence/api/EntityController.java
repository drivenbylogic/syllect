package com.syllect.intelligence.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.syllect.intelligence.api.dto.EntityDtos.CreateEntityRequest;
import com.syllect.intelligence.api.dto.EntityDtos.CreateRelationshipRequest;
import com.syllect.intelligence.api.dto.EntityDtos.EntityDetailResponse;
import com.syllect.intelligence.api.dto.EntityDtos.EntitySummaryResponse;
import com.syllect.intelligence.api.dto.EntityDtos.MergeCandidateResponse;
import com.syllect.intelligence.api.dto.EntityDtos.MergeEntitiesRequest;
import com.syllect.intelligence.api.dto.EntityDtos.MergeHistoryResponse;
import com.syllect.intelligence.api.dto.EntityDtos.RelationshipResponse;
import com.syllect.intelligence.api.dto.PageResponse;
import com.syllect.intelligence.api.security.SyllectUserPrincipal;
import com.syllect.intelligence.infrastructure.persistence.EntityMergeHistoryEntity;
import com.syllect.intelligence.infrastructure.persistence.EntityRecord;
import com.syllect.intelligence.infrastructure.persistence.EntityRelationshipEntity;
import com.syllect.intelligence.platform.entity.EntityService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/entities")
public class EntityController {

    private static final int MAX_PAGE_SIZE = 100;

    private final EntityService entityService;
    private final ObjectMapper objectMapper;

    public EntityController(EntityService entityService, ObjectMapper objectMapper) {
        this.entityService = entityService;
        this.objectMapper = objectMapper;
    }

    @GetMapping
    public PageResponse<EntitySummaryResponse> list(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                Sort.by(Sort.Direction.DESC, "updatedAt")
        );
        Page<EntityRecord> result = entityService.listActive(principal.getId(), pageable);
        return PageResponse.from(result, EntitySummaryResponse::from);
    }

    @PostMapping
    public ResponseEntity<EntityDetailResponse> create(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @Valid @RequestBody CreateEntityRequest request) {
        EntityRecord created = entityService.createEntity(
                principal.getId(),
                request.canonicalName(),
                request.primaryDomain(),
                request.locationHint(),
                request.aliases(),
                request.identifiers(),
                request.sourceId()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(toDetail(created, principal.getId()));
    }

    @GetMapping("/{entityId}")
    public EntityDetailResponse get(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @PathVariable UUID entityId) {
        EntityRecord entity = entityService.getOwned(entityId, principal.getId());
        return toDetail(entity, principal.getId());
    }

    @PostMapping("/{entityId}/relationships")
    public ResponseEntity<RelationshipResponse> addRelationship(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @PathVariable UUID entityId,
            @Valid @RequestBody CreateRelationshipRequest request) {
        EntityRelationshipEntity rel = entityService.addRelationship(
                principal.getId(),
                entityId,
                request.toEntityId(),
                request.relationshipType(),
                request.sourceId(),
                request.confidence() != null ? request.confidence() : 0.80
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(RelationshipResponse.from(rel));
    }

    @GetMapping("/candidates")
    public List<MergeCandidateResponse> listMergeCandidates(
            @AuthenticationPrincipal SyllectUserPrincipal principal) {
        return entityService.listPendingCandidates(principal.getId()).stream()
                .map(c -> MergeCandidateResponse.from(c, objectMapper))
                .toList();
    }

    @PostMapping("/candidates/{candidateId}/reject")
    public ResponseEntity<Void> rejectCandidate(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @PathVariable UUID candidateId) {
        entityService.rejectCandidate(principal.getId(), candidateId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/merge")
    public MergeHistoryResponse merge(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @Valid @RequestBody MergeEntitiesRequest request) {
        EntityMergeHistoryEntity history = entityService.mergeEntities(
                principal.getId(),
                request.sourceEntityId(),
                request.targetEntityId(),
                request.reason()
        );
        return MergeHistoryResponse.from(history);
    }

    @PostMapping("/merges/{mergeId}/revert")
    public MergeHistoryResponse revertMerge(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @PathVariable UUID mergeId) {
        return MergeHistoryResponse.from(entityService.revertMerge(principal.getId(), mergeId));
    }

    private EntityDetailResponse toDetail(EntityRecord entity, UUID ownerId) {
        return EntityDetailResponse.from(
                entity,
                entityService.getAliases(entity.getId()),
                entityService.getIdentifiers(entity.getId()),
                entityService.getRelationships(entity.getId(), ownerId)
        );
    }
}
