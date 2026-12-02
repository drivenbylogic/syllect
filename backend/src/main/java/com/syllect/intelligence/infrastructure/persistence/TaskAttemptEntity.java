package com.syllect.intelligence.infrastructure.persistence;

import com.syllect.intelligence.platform.workflow.TaskStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "task_attempts")
public class TaskAttemptEntity {

    @Id
    private UUID id;

    @Column(name = "task_run_id", nullable = false)
    private UUID taskRunId;

    @Column(name = "attempt_number", nullable = false)
    private int attemptNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private TaskStatus status;

    @Column(name = "worker_id", nullable = false, length = 120)
    private String workerId;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "duration_ms")
    private Long durationMs;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column
    private Boolean retryable;

    protected TaskAttemptEntity() {
    }

    public TaskAttemptEntity(
            UUID id,
            UUID taskRunId,
            int attemptNumber,
            TaskStatus status,
            String workerId,
            Instant startedAt) {
        this.id = id;
        this.taskRunId = taskRunId;
        this.attemptNumber = attemptNumber;
        this.status = status;
        this.workerId = workerId;
        this.startedAt = startedAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getTaskRunId() {
        return taskRunId;
    }

    public int getAttemptNumber() {
        return attemptNumber;
    }

    public TaskStatus getStatus() {
        return status;
    }

    public void setStatus(TaskStatus status) {
        this.status = status;
    }

    public String getWorkerId() {
        return workerId;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(Instant completedAt) {
        this.completedAt = completedAt;
    }

    public Long getDurationMs() {
        return durationMs;
    }

    public void setDurationMs(Long durationMs) {
        this.durationMs = durationMs;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public Boolean getRetryable() {
        return retryable;
    }

    public void setRetryable(Boolean retryable) {
        this.retryable = retryable;
    }
}
