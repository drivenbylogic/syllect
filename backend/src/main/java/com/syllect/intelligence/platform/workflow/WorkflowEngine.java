package com.syllect.intelligence.platform.workflow;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.syllect.intelligence.infrastructure.persistence.TaskAttemptEntity;
import com.syllect.intelligence.infrastructure.persistence.TaskAttemptRepository;
import com.syllect.intelligence.infrastructure.persistence.TaskClaimRepository;
import com.syllect.intelligence.infrastructure.persistence.TaskRunEntity;
import com.syllect.intelligence.infrastructure.persistence.TaskRunRepository;
import com.syllect.intelligence.infrastructure.persistence.WorkflowExecutionLogEntity;
import com.syllect.intelligence.infrastructure.persistence.WorkflowExecutionLogRepository;
import com.syllect.intelligence.infrastructure.persistence.WorkflowRunEntity;
import com.syllect.intelligence.infrastructure.persistence.WorkflowRunRepository;
import com.syllect.intelligence.platform.capability.CapabilityContext;
import com.syllect.intelligence.platform.capability.CapabilityExecutionException;
import com.syllect.intelligence.platform.capability.CapabilityHandler;
import com.syllect.intelligence.platform.capability.CapabilityRegistry;
import com.syllect.intelligence.platform.capability.CapabilityResult;
import jakarta.annotation.PreDestroy;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WorkflowEngine {

    private static final Logger log = LoggerFactory.getLogger(WorkflowEngine.class);
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};
    private static final TypeReference<List<String>> LIST_TYPE = new TypeReference<>() {};

    private final TaskClaimRepository taskClaimRepository;
    private final TaskRunRepository taskRunRepository;
    private final TaskAttemptRepository taskAttemptRepository;
    private final WorkflowRunRepository workflowRunRepository;
    private final WorkflowExecutionLogRepository logRepository;
    private final CapabilityRegistry capabilityRegistry;
    private final WorkflowProperties properties;
    private final ObjectMapper objectMapper;
    private final ExecutorService workerPool;
    private final ExecutorService taskTimeoutExecutor;
    private final Map<UUID, Future<?>> activeExecutions = new ConcurrentHashMap<>();
    private final Set<UUID> cancellingWorkflows = ConcurrentHashMap.newKeySet();

    public WorkflowEngine(
            TaskClaimRepository taskClaimRepository,
            TaskRunRepository taskRunRepository,
            TaskAttemptRepository taskAttemptRepository,
            WorkflowRunRepository workflowRunRepository,
            WorkflowExecutionLogRepository logRepository,
            CapabilityRegistry capabilityRegistry,
            WorkflowProperties properties,
            ObjectMapper objectMapper) {
        this.taskClaimRepository = taskClaimRepository;
        this.taskRunRepository = taskRunRepository;
        this.taskAttemptRepository = taskAttemptRepository;
        this.workflowRunRepository = workflowRunRepository;
        this.logRepository = logRepository;
        this.capabilityRegistry = capabilityRegistry;
        this.properties = properties;
        this.objectMapper = objectMapper;
        int threads = Math.max(1, properties.getWorkerThreads());
        this.workerPool = Executors.newFixedThreadPool(threads);
        this.taskTimeoutExecutor = Executors.newCachedThreadPool();
    }

    @Scheduled(fixedDelayString = "${syllect.workflow.poll-interval-ms:250}")
    public void pollAndDispatch() {
        if (!properties.isSchedulerEnabled()) {
            return;
        }
        int maxDispatch = Math.max(1, properties.getWorkerThreads());
        for (int i = 0; i < maxDispatch; i++) {
            String workerId = "worker-" + UUID.randomUUID().toString().substring(0, 8);
            Instant now = Instant.now();
            Instant leaseExpiresAt = now.plusSeconds(properties.getLeaseDurationSeconds());
            Optional<UUID> claimed = taskClaimRepository.claimNextTask(workerId, now, leaseExpiresAt);
            if (claimed.isEmpty()) {
                break;
            }
            UUID taskId = claimed.get();
            workerPool.submit(() -> executeClaimedTask(taskId, workerId));
        }
    }

    public void triggerDispatch() {
        if (properties.isSchedulerEnabled()) {
            workerPool.submit(this::pollAndDispatch);
        }
    }

    public void markWorkflowCancelling(UUID workflowRunId) {
        cancellingWorkflows.add(workflowRunId);
    }

    public void signalCancelTask(UUID taskRunId) {
        Future<?> future = activeExecutions.get(taskRunId);
        if (future != null) {
            future.cancel(true);
        }
    }

    public void executeClaimedTask(UUID taskId, String workerId) {
        TaskRunEntity task = taskRunRepository.findById(taskId).orElse(null);
        if (task == null) {
            return;
        }
        WorkflowRunEntity workflow = workflowRunRepository.findById(task.getWorkflowRunId()).orElse(null);
        if (workflow == null) {
            return;
        }

        if (workflow.getStatus() == WorkflowRunStatus.CANCELLED) {
            markTaskCancelled(task, "Workflow run was cancelled before execution");
            evaluateDownstreamAndRunStatus(workflow.getId());
            return;
        }

        markWorkflowRunning(workflow.getId());

        Instant attemptStart = Instant.now();
        TaskAttemptEntity attempt = taskAttemptRepository.save(new TaskAttemptEntity(
                UUID.randomUUID(),
                task.getId(),
                task.getAttemptCount(),
                TaskStatus.RUNNING,
                workerId,
                attemptStart
        ));

        appendLog(workflow.getId(), task.getId(), "INFO",
                "Worker " + workerId + " started node '" + task.getNodeKey()
                        + "' (attempt " + task.getAttemptCount() + ")");

        try {
            CapabilityHandler handler = capabilityRegistry.find(task.getCapabilityId())
                    .orElseThrow(() -> new CapabilityExecutionException(
                            "Unknown capability: " + task.getCapabilityId(), false));

            Map<String, Object> params = readJsonMap(task.getParamsJson());
            Map<String, Map<String, Object>> upstreamOutputs = loadUpstreamOutputs(task);

            CapabilityContext context = new CapabilityContext(
                    workflow.getId(),
                    task.getId(),
                    task.getNodeKey(),
                    task.getAttemptCount(),
                    upstreamOutputs,
                    () -> isWorkflowCancelled(workflow.getId()),
                    msg -> appendLog(workflow.getId(), task.getId(), "INFO", msg)
            );

            Future<CapabilityResult> future = taskTimeoutExecutor.submit(() -> handler.execute(params, context));
            activeExecutions.put(task.getId(), future);

            CapabilityResult result;
            try {
                result = future.get(task.getTimeoutSeconds(), TimeUnit.SECONDS);
            } catch (TimeoutException e) {
                future.cancel(true);
                throw new CapabilityExecutionException(
                        "Task timed out after " + task.getTimeoutSeconds() + "s", true, e);
            } catch (InterruptedException e) {
                future.cancel(true);
                Thread.currentThread().interrupt();
                throw new CapabilityExecutionException("Task execution interrupted", false, e);
            } catch (ExecutionException e) {
                Throwable cause = e.getCause();
                if (cause instanceof CapabilityExecutionException cee) {
                    throw cee;
                }
                throw new CapabilityExecutionException(
                        cause != null ? cause.getMessage() : "Task execution error", false, cause);
            } finally {
                activeExecutions.remove(task.getId());
            }

            if (isWorkflowCancelled(workflow.getId())) {
                completeAttempt(attempt, TaskStatus.CANCELLED, attemptStart, "Cancelled during execution", false);
                markTaskCancelled(task, "Workflow run cancelled");
                evaluateDownstreamAndRunStatus(workflow.getId());
                return;
            }

            String outputJson = objectMapper.writeValueAsString(result.output());
            completeTaskSuccess(task.getId(), outputJson);
            completeAttempt(attempt, TaskStatus.COMPLETED, attemptStart, null, null);
            appendLog(workflow.getId(), task.getId(), "INFO",
                    "Node '" + task.getNodeKey() + "' completed successfully");
            evaluateDownstreamAndRunStatus(workflow.getId());
        } catch (CapabilityExecutionException ex) {
            handleTaskFailure(task.getId(), workflow.getId(), attempt, attemptStart, ex.getMessage(), ex.isRetryable());
        } catch (Exception ex) {
            log.error("Unexpected failure executing task {}", taskId, ex);
            handleTaskFailure(task.getId(), workflow.getId(), attempt, attemptStart, ex.getMessage(), false);
        }
    }

    @Transactional
    public void evaluateDownstreamAndRunStatus(UUID workflowRunId) {
        WorkflowRunEntity workflow = workflowRunRepository.findById(workflowRunId).orElse(null);
        if (workflow == null) {
            return;
        }
        List<TaskRunEntity> allTasks = taskRunRepository.findByWorkflowRunIdOrderByCreatedAtAsc(workflowRunId);
        Map<String, TaskRunEntity> byKey = new LinkedHashMap<>();
        for (TaskRunEntity t : allTasks) {
            byKey.put(t.getNodeKey(), t);
        }

        if (cancellingWorkflows.contains(workflowRunId)) {
            workflow.setStatus(WorkflowRunStatus.CANCELLED);
        }

        if (workflow.getStatus() != WorkflowRunStatus.CANCELLED) {
            for (TaskRunEntity task : allTasks) {
                if (task.getStatus() != TaskStatus.PENDING) {
                    continue;
                }
                List<String> deps = readJsonList(task.getDependsOnJson());
                boolean allTerminal = deps.stream()
                        .map(byKey::get)
                        .allMatch(dep -> dep != null && TaskStateMachine.isTerminal(dep.getStatus()));
                if (!allTerminal) {
                    continue;
                }

                boolean shouldRun = switch (task.getConditionType()) {
                    case ON_ALL_SUCCESS -> deps.stream()
                            .map(byKey::get)
                            .allMatch(dep -> dep != null && dep.getStatus() == TaskStatus.COMPLETED);
                    case ON_ANY_SUCCESS -> deps.stream()
                            .map(byKey::get)
                            .anyMatch(dep -> dep != null && dep.getStatus() == TaskStatus.COMPLETED);
                    case ALWAYS -> true;
                };

                if (shouldRun) {
                    TaskStateMachine.assertTransition(task.getStatus(), TaskStatus.READY);
                    task.setStatus(TaskStatus.READY);
                    taskRunRepository.save(task);
                } else {
                    TaskStateMachine.assertTransition(task.getStatus(), TaskStatus.CANCELLED);
                    task.setStatus(TaskStatus.CANCELLED);
                    task.setCompletedAt(Instant.now());
                    task.setLastError("Skipped because upstream dependency condition was not met");
                    taskRunRepository.save(task);
                    appendLog(workflowRunId, task.getId(), "WARN",
                            "Skipped node '" + task.getNodeKey() + "' due to upstream failure/cancellation");
                }
            }
        }

        // Recompute workflow progress counters & status
        List<TaskRunEntity> refreshed = taskRunRepository.findByWorkflowRunIdOrderByCreatedAtAsc(workflowRunId);
        int completed = 0;
        int failed = 0;
        int cancelled = 0;
        int nonTerminal = 0;
        for (TaskRunEntity t : refreshed) {
            switch (t.getStatus()) {
                case COMPLETED -> completed++;
                case FAILED -> failed++;
                case CANCELLED -> cancelled++;
                default -> nonTerminal++;
            }
        }
        workflow.setTasksCompleted(completed);
        workflow.setTasksFailed(failed);
        workflow.setTasksCancelled(cancelled);

        if (nonTerminal == 0) {
            if (workflow.getCompletedAt() == null) {
                workflow.setCompletedAt(Instant.now());
            }
            if (cancellingWorkflows.contains(workflowRunId)) {
            workflow.setStatus(WorkflowRunStatus.CANCELLED);
        }

        if (workflow.getStatus() != WorkflowRunStatus.CANCELLED) {
                if (failed == 0 && cancelled == 0) {
                    workflow.setStatus(WorkflowRunStatus.COMPLETED);
                } else if (completed > 0) {
                    workflow.setStatus(WorkflowRunStatus.PARTIAL_SUCCESS);
                } else {
                    workflow.setStatus(WorkflowRunStatus.FAILED);
                }
            }
            appendLog(workflowRunId, null, "INFO",
                    "Workflow finished with status " + workflow.getStatus());
        }
        workflowRunRepository.save(workflow);
    }

    @Transactional
    protected void markWorkflowRunning(UUID workflowRunId) {
        WorkflowRunEntity workflow = workflowRunRepository.findById(workflowRunId).orElse(null);
        if (workflow != null && workflow.getStatus() == WorkflowRunStatus.PENDING) {
            workflow.setStatus(WorkflowRunStatus.RUNNING);
            if (workflow.getStartedAt() == null) {
                workflow.setStartedAt(Instant.now());
            }
            workflowRunRepository.save(workflow);
        }
    }

    @Transactional
    protected void completeTaskSuccess(UUID taskId, String outputJson) {
        TaskRunEntity task = taskRunRepository.findById(taskId).orElseThrow();
        if (task.getStatus() == TaskStatus.RUNNING) {
            TaskStateMachine.assertTransition(task.getStatus(), TaskStatus.COMPLETED);
            task.setStatus(TaskStatus.COMPLETED);
        }
        task.setOutputJson(outputJson);
        task.setCompletedAt(Instant.now());
        task.setLeaseOwner(null);
        task.setLeaseExpiresAt(null);
        task.setLastError(null);
        taskRunRepository.save(task);
    }

    @Transactional
    protected void markTaskCancelled(TaskRunEntity task, String reason) {
        TaskRunEntity fresh = taskRunRepository.findById(task.getId()).orElse(null);
        if (fresh == null || TaskStateMachine.isTerminal(fresh.getStatus())) {
            return;
        }
        TaskStateMachine.assertTransition(fresh.getStatus(), TaskStatus.CANCELLED);
        fresh.setStatus(TaskStatus.CANCELLED);
        fresh.setCompletedAt(Instant.now());
        fresh.setLeaseOwner(null);
        fresh.setLeaseExpiresAt(null);
        fresh.setLastError(reason);
        taskRunRepository.save(fresh);
    }

    @Transactional
    protected void handleTaskFailure(
            UUID taskId,
            UUID workflowRunId,
            TaskAttemptEntity attempt,
            Instant attemptStart,
            String errorMessage,
            boolean retryable) {
        TaskRunEntity task = taskRunRepository.findById(taskId).orElse(null);
        if (task == null) {
            return;
        }
        if (isWorkflowCancelled(workflowRunId)) {
            completeAttempt(attempt, TaskStatus.CANCELLED, attemptStart, "Workflow cancelled", false);
            markTaskCancelled(task, "Workflow cancelled");
            evaluateDownstreamAndRunStatus(workflowRunId);
            return;
        }

        boolean canRetry = retryable && task.getAttemptCount() <= task.getMaxRetries();
        if (canRetry) {
            long delayMs = properties.getBaseRetryDelayMs() * (1L << Math.max(0, task.getAttemptCount() - 1));
            TaskStateMachine.assertTransition(task.getStatus(), TaskStatus.RETRYING);
            task.setStatus(TaskStatus.RETRYING);
            task.setNextRunAt(Instant.now().plusMillis(delayMs));
            task.setLeaseOwner(null);
            task.setLeaseExpiresAt(null);
            task.setLastError(errorMessage);
            taskRunRepository.save(task);
            completeAttempt(attempt, TaskStatus.RETRYING, attemptStart, errorMessage, true);
            appendLog(workflowRunId, taskId, "WARN",
                    "Node '" + task.getNodeKey() + "' failed (retryable); scheduled retry in "
                            + delayMs + "ms: " + errorMessage);
        } else {
            TaskStateMachine.assertTransition(task.getStatus(), TaskStatus.FAILED);
            task.setStatus(TaskStatus.FAILED);
            task.setCompletedAt(Instant.now());
            task.setLeaseOwner(null);
            task.setLeaseExpiresAt(null);
            task.setLastError(errorMessage);
            taskRunRepository.save(task);
            completeAttempt(attempt, TaskStatus.FAILED, attemptStart, errorMessage, retryable);
            appendLog(workflowRunId, taskId, "ERROR",
                    "Node '" + task.getNodeKey() + "' failed permanently: " + errorMessage);
            evaluateDownstreamAndRunStatus(workflowRunId);
        }
    }

    private void completeAttempt(
            TaskAttemptEntity attempt,
            TaskStatus status,
            Instant startedAt,
            String errorMessage,
            Boolean retryable) {
        Instant now = Instant.now();
        attempt.setStatus(status);
        attempt.setCompletedAt(now);
        attempt.setDurationMs(Duration.between(startedAt, now).toMillis());
        attempt.setErrorMessage(errorMessage);
        attempt.setRetryable(retryable);
        taskAttemptRepository.save(attempt);
    }

    private boolean isWorkflowCancelled(UUID workflowRunId) {
        if (cancellingWorkflows.contains(workflowRunId)) {
            return true;
        }
        return workflowRunRepository.findById(workflowRunId)
                .map(w -> w.getStatus() == WorkflowRunStatus.CANCELLED)
                .orElse(true);
    }

    private Map<String, Map<String, Object>> loadUpstreamOutputs(TaskRunEntity task) {
        List<String> deps = readJsonList(task.getDependsOnJson());
        if (deps.isEmpty()) {
            return Map.of();
        }
        List<TaskRunEntity> all = taskRunRepository.findByWorkflowRunIdOrderByCreatedAtAsc(task.getWorkflowRunId());
        Map<String, Map<String, Object>> outputs = new LinkedHashMap<>();
        for (TaskRunEntity candidate : all) {
            if (deps.contains(candidate.getNodeKey())
                    && candidate.getStatus() == TaskStatus.COMPLETED
                    && candidate.getOutputJson() != null) {
                outputs.put(candidate.getNodeKey(), readJsonMap(candidate.getOutputJson()));
            }
        }
        return outputs;
    }

    private void appendLog(UUID workflowRunId, UUID taskRunId, String level, String message) {
        logRepository.save(new WorkflowExecutionLogEntity(
                UUID.randomUUID(), workflowRunId, taskRunId, level, message));
    }

    private Map<String, Object> readJsonMap(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(json, MAP_TYPE);
        } catch (Exception e) {
            throw new IllegalStateException("Invalid JSON map stored in task", e);
        }
    }

    private List<String> readJsonList(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, LIST_TYPE);
        } catch (Exception e) {
            throw new IllegalStateException("Invalid JSON list stored in task", e);
        }
    }

    @PreDestroy
    public void shutdown() {
        workerPool.shutdownNow();
        taskTimeoutExecutor.shutdownNow();
    }
}
