package com.syllect.intelligence.api;

import com.syllect.intelligence.api.dto.ClaimDtos.AttachEvidenceRequest;
import com.syllect.intelligence.api.dto.ClaimDtos.ClaimResponse;
import com.syllect.intelligence.api.dto.ClaimDtos.CreateClaimRequest;
import com.syllect.intelligence.api.dto.ClaimDtos.CreateEvidenceRequest;
import com.syllect.intelligence.api.dto.ClaimDtos.EvidenceResponse;
import com.syllect.intelligence.api.security.SyllectUserPrincipal;
import com.syllect.intelligence.infrastructure.persistence.ClaimEntity;
import com.syllect.intelligence.infrastructure.persistence.EvidenceEntity;
import com.syllect.intelligence.platform.evidence.ClaimService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ClaimController {

    private final ClaimService claimService;

    public ClaimController(ClaimService claimService) {
        this.claimService = claimService;
    }

    @GetMapping("/evidence")
    public List<EvidenceResponse> listEvidence(@AuthenticationPrincipal SyllectUserPrincipal principal) {
        return claimService.listEvidence(principal.getId()).stream()
                .map(EvidenceResponse::from)
                .toList();
    }

    @PostMapping("/evidence")
    public ResponseEntity<EvidenceResponse> createEvidence(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @Valid @RequestBody CreateEvidenceRequest request) {
        EvidenceEntity ev = claimService.createEvidence(
                principal.getId(),
                request.sourceId(),
                request.documentId(),
                request.sourceUrl(),
                request.locator(),
                request.excerpt(),
                request.extractionMethod(),
                request.retrievedAt()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(EvidenceResponse.from(ev));
    }

    @GetMapping("/entities/{entityId}/claims")
    public List<ClaimResponse> listClaims(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @PathVariable UUID entityId) {
        return claimService.listClaimsForEntity(principal.getId(), entityId).stream()
                .map(c -> ClaimResponse.from(c, claimService.getEvidenceForClaim(c.getId(), principal.getId())))
                .toList();
    }

    @PostMapping("/entities/{entityId}/claims")
    public ResponseEntity<ClaimResponse> createClaim(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @PathVariable UUID entityId,
            @Valid @RequestBody CreateClaimRequest request) {
        ClaimEntity claim = claimService.createClaim(
                principal.getId(),
                entityId,
                request.predicate(),
                request.value(),
                request.provenanceType(),
                request.observedAt(),
                request.freshUntil(),
                request.evidenceIds(),
                request.stance()
        );
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ClaimResponse.from(claim, claimService.getEvidenceForClaim(claim.getId(), principal.getId())));
    }

    @PostMapping("/claims/{claimId}/evidence")
    public ClaimResponse attachEvidence(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @PathVariable UUID claimId,
            @Valid @RequestBody AttachEvidenceRequest request) {
        ClaimEntity claim = claimService.attachEvidence(
                principal.getId(), claimId, request.evidenceId(), request.stance());
        return ClaimResponse.from(claim, claimService.getEvidenceForClaim(claim.getId(), principal.getId()));
    }

    @PostMapping("/entities/{entityId}/verify")
    public List<ClaimResponse> verifyEntity(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @PathVariable UUID entityId) {
        return claimService.verifyEntityClaims(principal.getId(), entityId).stream()
                .map(c -> ClaimResponse.from(c, claimService.getEvidenceForClaim(c.getId(), principal.getId())))
                .toList();
    }
}
