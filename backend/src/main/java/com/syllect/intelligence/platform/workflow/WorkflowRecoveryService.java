package com.syllect.intelligence.platform.workflow;

import com.syllect.intelligence.infrastructure.persistence.TaskRunEntity;
import com.syllect.intelligence.infrastructure.persistence.TaskRunRepository;
import com.syllect.intelligence.infrastructure.persistence.WorkflowExecutionLogEntity;
import com.syllect.intelligence.infrastructure.persistence.WorkflowExecutionLogRepository;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Recovers stale running task leases and re-evaluates pending tasks after restart or worker crash.
 */
@Service
public class WorkflowRecoveryService {

    private final TaskRunRepository taskRunRepository;
    private final WorkflowExecutionLogRepository logRepository;
    private final WorkflowEngine workflowEngine;
    private final WorkflowProperties properties;

    public WorkflowRecoveryService(
            TaskRunRepository taskRunRepository,
            WorkflowExecutionLogRepository logRepository,
            WorkflowEngine workflowEngine,
            WorkflowProperties properties) {
        this.taskRunRepository = taskRunRepository;
        this.logRepository = logRepository;
        this.workflowEngine = workflowEngine;
        this.properties = properties;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        recoverStaleTasks();
    }

    @Scheduled(fixedDelayString = "${syllect.workflow.recovery-interval-ms:5000}")
    public void scheduledRecovery() {
        if (properties.isSchedulerEnabled()) {
            recoverStaleTasks();
        }
    }

    @Transactional
    public int recoverStaleTasks() {
        Instant now = Instant.now();
        List<TaskRunEntity> staleTasks = taskRunRepository.findByStatusAndLeaseExpiresAtBefore(TaskStatus.RUNNING, now);
        Set<UUID> workflowsToReevaluate = new HashSet<>();

        for (TaskRunEntity task : staleTasks) {
            if (task.getAttemptCount() <= task.getMaxRetries()) {
                TaskStateMachine.assertTransition(task.getStatus(), TaskStatus.RETRYING);
                task.setStatus(TaskStatus.RETRYING);
                task.setNextRunAt(now);
                task.setLeaseOwner(null);
                task.setLeaseExpiresAt(null);
                task.setLastError("Recovered stale running lease");
                taskRunRepository.save(task);
                logRepository.save(new WorkflowExecutionLogEntity(
                        UUID.randomUUID(),
                        task.getWorkflowRunId(),
                        task.getId(),
                        "WARN",
                        "Recovered stale lease for node '" + task.getNodeKey() + "' -> RETRYING"
                ));
            } else {
                TaskStateMachine.assertTransition(task.getStatus(), TaskStatus.FAILED);
                task.setStatus(TaskStatus.FAILED);
                task.setCompletedAt(now);
                task.setLeaseOwner(null);
                task.setLeaseExpiresAt(null);
                task.setLastError("Lease expired and retries exhausted");
                taskRunRepository.save(task);
                logRepository.save(new WorkflowExecutionLogEntity(
                        UUID.randomUUID(),
                        task.getWorkflowRunId(),
                        task.getId(),
                        "ERROR",
                        "Stale lease for node '" + task.getNodeKey() + "' exhausted retries -> FAILED"
                ));
                workflowsToReevaluate.add(task.getWorkflowRunId());
            }
        }

        // Also re-evaluate workflows that still have PENDING tasks (e.g., crash right after completion)
        for (TaskRunEntity pending : taskRunRepository.findByStatus(TaskStatus.PENDING)) {
            workflowsToReevaluate.add(pending.getWorkflowRunId());
        }

        for (UUID workflowRunId : workflowsToReevaluate) {
            workflowEngine.evaluateDownstreamAndRunStatus(workflowRunId);
        }
        return staleTasks.size();
    }
}
