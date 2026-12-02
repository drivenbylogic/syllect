package com.syllect.intelligence.outcome;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.syllect.intelligence.infrastructure.persistence.ClaimEntity;
import com.syllect.intelligence.infrastructure.persistence.EntityRecord;
import com.syllect.intelligence.infrastructure.persistence.OutcomeResultEntity;
import com.syllect.intelligence.infrastructure.persistence.OutcomeResultRepository;
import com.syllect.intelligence.infrastructure.persistence.WorkflowRunEntity;
import com.syllect.intelligence.platform.entity.EntityService;
import com.syllect.intelligence.platform.evidence.ClaimService;
import com.syllect.intelligence.platform.evidence.ClaimService.EvidenceLinkView;
import com.syllect.intelligence.platform.workflow.WorkflowDefinitionSpec;
import com.syllect.intelligence.platform.workflow.WorkflowService;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OutcomeExecutionService {

    private final OutcomeModuleRegistry moduleRegistry;
    private final WorkflowService workflowService;
    private final EntityService entityService;
    private final ClaimService claimService;
    private final OutcomeResultRepository resultRepository;
    private final ObjectMapper objectMapper;

    public OutcomeExecutionService(
            OutcomeModuleRegistry moduleRegistry,
            WorkflowService workflowService,
            EntityService entityService,
            ClaimService claimService,
            OutcomeResultRepository resultRepository,
            ObjectMapper objectMapper) {
        this.moduleRegistry = moduleRegistry;
        this.workflowService = workflowService;
        this.entityService = entityService;
        this.claimService = claimService;
        this.resultRepository = resultRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public WorkflowRunEntity startModuleWorkflow(
            UUID ownerId,
            UUID researchRunId,
            String moduleId,
            String objective,
            Map<String, Object> inputs) {
        OutcomeModule module = moduleRegistry.getRequired(moduleId);
        Map<String, Object> safeInputs = inputs != null ? inputs : Map.of();
        WorkflowDefinitionSpec spec = module.buildWorkflowTemplate(objective, safeInputs);
        return workflowService.createAndStart(ownerId, researchRunId, spec);
    }

    @Transactional
    public OutcomeResultEntity evaluateEntity(
            UUID ownerId,
            String moduleId,
            UUID entityId,
            UUID researchRunId,
            UUID workflowRunId,
            Map<String, Object> inputs) {
        OutcomeModule module = moduleRegistry.getRequired(moduleId);
        EntityRecord entity = entityService.getOwned(entityId, ownerId);
        List<ClaimEntity> claims = claimService.listClaimsForEntity(ownerId, entityId);
        Map<UUID, List<EvidenceLinkView>> evidenceByClaimId = new LinkedHashMap<>();
        for (ClaimEntity claim : claims) {
            evidenceByClaimId.put(claim.getId(), claimService.getEvidenceForClaim(claim.getId(), ownerId));
        }

        OutcomeContext ctx = new OutcomeContext(
                ownerId,
                researchRunId,
                workflowRunId,
                entity,
                inputs != null ? inputs : Map.of(),
                claims,
                evidenceByClaimId
        );

        OutcomeEvaluationResult eval = module.evaluate(ctx);
        return resultRepository.save(new OutcomeResultEntity(
                UUID.randomUUID(),
                ownerId,
                researchRunId,
                workflowRunId,
                entityId,
                eval.moduleId(),
                eval.moduleVersion(),
                eval.schemaVersion(),
                eval.qualificationLabel(),
                eval.score(),
                toJson(eval.observations()),
                toJson(eval.inferences()),
                toJson(eval.recommendations()),
                toJson(eval.evidenceIds()),
                toJson(eval.structuredOutput())
        ));
    }

    @Transactional(readOnly = true)
    public Page<OutcomeResultEntity> listResults(UUID ownerId, Pageable pageable) {
        return resultRepository.findByOwnerId(ownerId, pageable);
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            return "{}";
        }
    }
}
