package com.syllect.intelligence.platform.ai.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.syllect.intelligence.application.BadRequestException;
import com.syllect.intelligence.infrastructure.persistence.AiPlanEntity;
import com.syllect.intelligence.infrastructure.persistence.AiPlanRepository;
import com.syllect.intelligence.infrastructure.persistence.WorkflowRunEntity;
import com.syllect.intelligence.platform.ai.ModelProfile;
import com.syllect.intelligence.platform.ai.PromptRegistry;
import com.syllect.intelligence.platform.ai.PromptTemplate;
import com.syllect.intelligence.platform.ai.StructuredAiClient;
import com.syllect.intelligence.platform.ai.StructuredAiClient.StructuredResult;
import com.syllect.intelligence.platform.ai.service.ObjectiveInterpreterService.InterpretedObjective;
import com.syllect.intelligence.platform.capability.CapabilityDescriptor;
import com.syllect.intelligence.platform.capability.CapabilityRegistry;
import com.syllect.intelligence.platform.workflow.ConditionType;
import com.syllect.intelligence.platform.workflow.DagValidator;
import com.syllect.intelligence.platform.workflow.WorkflowDefinitionSpec;
import com.syllect.intelligence.platform.workflow.WorkflowDefinitionSpec.WorkflowNodeSpec;
import com.syllect.intelligence.platform.workflow.WorkflowService;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AiPlannerService {

    private final PromptEnrichmentService promptEnrichmentService;
    private final ObjectiveInterpreterService interpreterService;
    private final StructuredAiClient aiClient;
    private final PromptRegistry promptRegistry;
    private final CapabilityRegistry capabilityRegistry;
    private final DagValidator dagValidator;
    private final WorkflowService workflowService;
    private final AiPlanRepository planRepository;
    private final AiEvaluatorService evaluatorService;
    private final ObjectMapper objectMapper;

    public AiPlannerService(
            PromptEnrichmentService promptEnrichmentService,
            ObjectiveInterpreterService interpreterService,
            StructuredAiClient aiClient,
            PromptRegistry promptRegistry,
            CapabilityRegistry capabilityRegistry,
            DagValidator dagValidator,
            WorkflowService workflowService,
            AiPlanRepository planRepository,
            AiEvaluatorService evaluatorService,
            ObjectMapper objectMapper) {
        this.promptEnrichmentService = promptEnrichmentService;
        this.interpreterService = interpreterService;
        this.aiClient = aiClient;
        this.promptRegistry = promptRegistry;
        this.capabilityRegistry = capabilityRegistry;
        this.dagValidator = dagValidator;
        this.workflowService = workflowService;
        this.planRepository = planRepository;
        this.evaluatorService = evaluatorService;
        this.objectMapper = objectMapper;
    }

    @Transactional(noRollbackFor = BadRequestException.class)
    public AiPlanOutcome createPlan(
            UUID ownerId,
            UUID researchRunId,
            String objective,
            String outcomeProfile,
            boolean executeImmediately) {
        String enrichedObjective = promptEnrichmentService
                .enrichObjective(ownerId, researchRunId, objective, outcomeProfile)
                .enrichedObjective();

        StructuredResult<InterpretedObjective> interpreted =
                interpreterService.interpret(ownerId, researchRunId, enrichedObjective, outcomeProfile);

        PromptTemplate prompt = promptRegistry.get("workflow-planner");
        String capabilityCatalog = capabilityRegistry.listDescriptors().stream()
                .map(d -> d.id() + "(" + d.inputSchema().stream()
                        .map(f -> f.name() + ":" + f.type() + (f.required() ? "*" : "?"))
                        .collect(Collectors.joining(", ")) + ")")
                .collect(Collectors.joining("; "));

        String userMessage = "Goal: " + interpreted.value().goalSummary()
                + "\nOutcome Profile: " + outcomeProfile
                + "\nRegistered Capabilities & Input Schemas (*=required, ?=optional): " + capabilityCatalog
                + "\nMax Tasks Budget: " + interpreted.value().maxTasksBudget();

        StructuredResult<GeneratedPlan> planRes = aiClient.execute(
                ownerId,
                null,
                researchRunId,
                "planner",
                prompt,
                ModelProfile.REASONING_ANALYSIS,
                userMessage,
                GeneratedPlan.class,
                () -> defaultDeterministicPlan(interpreted.value())
        );

        GeneratedPlan generated = planRes.value();
        List<WorkflowNodeSpec> nodes = generated.nodes() == null ? List.of() : generated.nodes().stream()
                .map(n -> new WorkflowNodeSpec(
                        n.nodeKey(),
                        n.capabilityId(),
                        n.params() != null ? n.params() : Map.of(),
                        n.dependsOn() != null ? n.dependsOn() : List.of(),
                        ConditionType.ON_ALL_SUCCESS,
                        null,
                        null,
                        false
                ))
                .toList();

        WorkflowDefinitionSpec spec = new WorkflowDefinitionSpec(
                generated.name() != null && !generated.name().isBlank()
                        ? generated.name()
                        : "AI Research Plan",
                1,
                nodes,
                interpreted.value().maxTasksBudget(),
                interpreted.value().maxDurationSeconds()
        );

        AiPlanEntity planEntity = new AiPlanEntity(
                UUID.randomUUID(),
                ownerId,
                researchRunId,
                null,
                enrichedObjective,
                outcomeProfile,
                toJson(interpreted.value()),
                toJson(spec),
                generated.rationale(),
                planRes.promptVersion(),
                planRes.modelName(),
                "PLANNED"
        );

        try {
            dagValidator.validate(spec);
            planEntity.setStatus("VALIDATED");
            evaluatorService.recordEvaluation(ownerId, null, "PLAN_VALIDITY", 1.0, true,
                    Map.of("nodeCount", spec.nodes().size(), "usedFallback", planRes.usedFallback()));
        } catch (BadRequestException ex) {
            planEntity.setStatus("REJECTED");
            planRepository.save(planEntity);
            evaluatorService.recordEvaluation(ownerId, null, "PLAN_VALIDITY", 0.0, false,
                    Map.of("error", ex.getMessage()));
            throw ex;
        }

        WorkflowRunEntity workflowRun = null;
        if (executeImmediately) {
            workflowRun = workflowService.createAndStart(ownerId, researchRunId, spec);
            planEntity.setWorkflowRunId(workflowRun.getId());
            planEntity.setStatus("EXECUTED");
        }

        AiPlanEntity saved = planRepository.save(planEntity);
        return new AiPlanOutcome(saved, spec, workflowRun);
    }

    private GeneratedPlan defaultDeterministicPlan(InterpretedObjective interpreted) {
        return new GeneratedPlan(
                "Bounded Research Plan",
                "Deterministic fallback plan using registered core and discovery capabilities within budget.",
                List.of(
                        new PlannedNode(
                                "discover",
                                "acquisition.search",
                                Map.of("query", interpreted.goalSummary(), "limit", 5),
                                List.of()
                        ),
                        new PlannedNode(
                                "summarize",
                                "core.merge",
                                Map.of("summary", "Aggregate discovery output"),
                                List.of("discover")
                        )
                )
        );
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            return "{}";
        }
    }

    public record PlannedNode(
            String nodeKey,
            String capabilityId,
            Map<String, Object> params,
            List<String> dependsOn) {
    }

    public record GeneratedPlan(
            String name,
            String rationale,
            List<PlannedNode> nodes) {
    }

    public record AiPlanOutcome(
            AiPlanEntity plan,
            WorkflowDefinitionSpec spec,
            WorkflowRunEntity workflowRun) {
    }
}
