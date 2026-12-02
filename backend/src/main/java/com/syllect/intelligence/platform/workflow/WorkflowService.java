package com.syllect.intelligence.platform.workflow;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.syllect.intelligence.application.ResearchRunService;
import com.syllect.intelligence.application.ResourceNotFoundException;
import com.syllect.intelligence.infrastructure.persistence.TaskRunEntity;
import com.syllect.intelligence.infrastructure.persistence.TaskRunRepository;
import com.syllect.intelligence.infrastructure.persistence.WorkflowDefinitionEntity;
import com.syllect.intelligence.infrastructure.persistence.WorkflowDefinitionRepository;
import com.syllect.intelligence.infrastructure.persistence.WorkflowExecutionLogEntity;
import com.syllect.intelligence.infrastructure.persistence.WorkflowExecutionLogRepository;
import com.syllect.intelligence.infrastructure.persistence.WorkflowRunEntity;
import com.syllect.intelligence.infrastructure.persistence.WorkflowRunRepository;
import com.syllect.intelligence.platform.capability.CapabilityDescriptor;
import com.syllect.intelligence.platform.capability.CapabilityRegistry;
import com.syllect.intelligence.platform.policy.GovernanceService;
import com.syllect.intelligence.platform.workflow.WorkflowDefinitionSpec.WorkflowNodeSpec;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WorkflowService {

    private static final int DEFAULT_BUDGET_DURATION_SECONDS = 300;

    private final DagValidator dagValidator;
    private final CapabilityRegistry capabilityRegistry;
    private final ResearchRunService researchRunService;
    private final WorkflowDefinitionRepository definitionRepository;
    private final WorkflowRunRepository workflowRunRepository;
    private final TaskRunRepository taskRunRepository;
    private final WorkflowExecutionLogRepository logRepository;
    private final WorkflowEngine workflowEngine;
    private final GovernanceService governanceService;
    private final ObjectMapper objectMapper;

    public WorkflowService(
            DagValidator dagValidator,
            CapabilityRegistry capabilityRegistry,
            ResearchRunService researchRunService,
            WorkflowDefinitionRepository definitionRepository,
            WorkflowRunRepository workflowRunRepository,
            TaskRunRepository taskRunRepository,
            WorkflowExecutionLogRepository logRepository,
            WorkflowEngine workflowEngine,
            GovernanceService governanceService,
            ObjectMapper objectMapper) {
        this.dagValidator = dagValidator;
        this.capabilityRegistry = capabilityRegistry;
        this.researchRunService = researchRunService;
        this.definitionRepository = definitionRepository;
        this.workflowRunRepository = workflowRunRepository;
        this.taskRunRepository = taskRunRepository;
        this.logRepository = logRepository;
        this.workflowEngine = workflowEngine;
        this.governanceService = governanceService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public WorkflowRunEntity createAndStart(UUID ownerId, UUID researchRunId, WorkflowDefinitionSpec spec) {
        governanceService.assertWorkflowQuota(ownerId);
        dagValidator.validate(spec);

        if (researchRunId != null) {
            researchRunService.getOwned(researchRunId, ownerId);
        }

        int version = spec.version() != null ? spec.version() : 1;
        int budgetMaxTasks = spec.budgetMaxTasks() != null ? spec.budgetMaxTasks() : spec.nodes().size();
        int budgetMaxDuration = spec.budgetMaxDurationSeconds() != null
                ? spec.budgetMaxDurationSeconds()
                : DEFAULT_BUDGET_DURATION_SECONDS;

        WorkflowDefinitionEntity definition = definitionRepository.save(new WorkflowDefinitionEntity(
                UUID.randomUUID(),
                ownerId,
                spec.name().trim(),
                version,
                toJson(spec)
        ));

        WorkflowRunEntity workflowRun = workflowRunRepository.save(new WorkflowRunEntity(
                UUID.randomUUID(),
                researchRunId,
                definition.getId(),
                ownerId,
                spec.name().trim(),
                WorkflowRunStatus.PENDING,
                budgetMaxTasks,
                budgetMaxDuration,
                spec.nodes().size()
        ));

        for (WorkflowNodeSpec node : spec.nodes()) {
            CapabilityDescriptor descriptor = capabilityRegistry.find(node.capabilityId())
                    .orElseThrow()
                    .descriptor();
            List<String> deps = node.dependsOn() == null ? List.of() : node.dependsOn();
            TaskStatus initialStatus = deps.isEmpty()
                    ? (Boolean.TRUE.equals(node.requiresApproval()) ? TaskStatus.WAITING_FOR_APPROVAL : TaskStatus.READY)
                    : TaskStatus.PENDING;

            TaskRunEntity task = new TaskRunEntity(
                    UUID.randomUUID(),
                    workflowRun.getId(),
                    node.nodeKey(),
                    descriptor.id(),
                    descriptor.version(),
                    initialStatus,
                    toJson(deps),
                    node.conditionType() != null ? node.conditionType() : ConditionType.ON_ALL_SUCCESS,
                    toJson(node.params() != null ? node.params() : Map.of()),
                    node.maxRetries() != null ? node.maxRetries() : descriptor.defaultMaxRetries(),
                    node.timeoutSeconds() != null ? node.timeoutSeconds() : descriptor.defaultTimeoutSeconds()
            );
            taskRunRepository.save(task);
        }

        logRepository.save(new WorkflowExecutionLogEntity(
                UUID.randomUUID(),
                workflowRun.getId(),
                null,
                "INFO",
                "Workflow created with " + spec.nodes().size() + " node(s)"
        ));

        workflowEngine.triggerDispatch();
        return workflowRun;
    }

    @Transactional(readOnly = true)
    public Page<WorkflowRunEntity> listForOwner(UUID ownerId, Pageable pageable) {
        return workflowRunRepository.findByOwnerId(ownerId, pageable);
    }

    @Transactional(readOnly = true)
    public WorkflowRunEntity getOwned(UUID workflowRunId, UUID ownerId) {
        return workflowRunRepository.findByIdAndOwnerId(workflowRunId, ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("Workflow run not found"));
    }

    @Transactional(readOnly = true)
    public List<TaskRunEntity> getTasks(UUID workflowRunId) {
        return taskRunRepository.findByWorkflowRunIdOrderByCreatedAtAsc(workflowRunId);
    }

    @Transactional(readOnly = true)
    public List<WorkflowExecutionLogEntity> getLogs(UUID workflowRunId, UUID ownerId) {
        getOwned(workflowRunId, ownerId);
        return logRepository.findByWorkflowRunIdOrderByCreatedAtAsc(workflowRunId);
    }

    @Transactional
    public WorkflowRunEntity cancel(UUID workflowRunId, UUID ownerId) {
        WorkflowRunEntity workflow = getOwned(workflowRunId, ownerId);
        if (workflow.getStatus() == WorkflowRunStatus.COMPLETED
                || workflow.getStatus() == WorkflowRunStatus.PARTIAL_SUCCESS
                || workflow.getStatus() == WorkflowRunStatus.FAILED
                || workflow.getStatus() == WorkflowRunStatus.CANCELLED) {
            return workflow;
        }

        workflow.setStatus(WorkflowRunStatus.CANCELLED);
        workflow.setCompletedAt(Instant.now());
        workflowRunRepository.save(workflow);
        workflowEngine.markWorkflowCancelling(workflowRunId);

        List<TaskRunEntity> tasks = taskRunRepository.findByWorkflowRunIdOrderByCreatedAtAsc(workflowRunId);
        for (TaskRunEntity task : tasks) {
            if (task.getStatus() == TaskStatus.RUNNING) {
                workflowEngine.signalCancelTask(task.getId());
            } else if (!TaskStateMachine.isTerminal(task.getStatus())) {
                TaskStateMachine.assertTransition(task.getStatus(), TaskStatus.CANCELLED);
                task.setStatus(TaskStatus.CANCELLED);
                task.setCompletedAt(Instant.now());
                task.setLastError("Cancelled by user");
                taskRunRepository.save(task);
            }
        }

        logRepository.save(new WorkflowExecutionLogEntity(
                UUID.randomUUID(),
                workflowRunId,
                null,
                "WARN",
                "Workflow cancellation requested by user"
        ));

        workflowEngine.evaluateDownstreamAndRunStatus(workflowRunId);
        return workflowRunRepository.findById(workflowRunId).orElseThrow();
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize JSON", e);
        }
    }
}
