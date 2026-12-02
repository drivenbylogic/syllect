package com.syllect.intelligence.outcome;

import com.syllect.intelligence.infrastructure.persistence.ClaimEntity;
import com.syllect.intelligence.infrastructure.persistence.EntityRecord;
import com.syllect.intelligence.platform.evidence.ClaimService.EvidenceLinkView;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record OutcomeContext(
        UUID ownerId,
        UUID researchRunId,
        UUID workflowRunId,
        EntityRecord entity,
        Map<String, Object> inputs,
        List<ClaimEntity> claims,
        Map<UUID, List<EvidenceLinkView>> evidenceByClaimId) {
}
