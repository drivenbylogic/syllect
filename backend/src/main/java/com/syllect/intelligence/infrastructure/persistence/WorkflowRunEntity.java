package com.syllect.intelligence.infrastructure.persistence;

import com.syllect.intelligence.platform.workflow.WorkflowRunStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "workflow_runs")
public class WorkflowRunEntity {

    @Id
    private UUID id;

    @Column(name = "research_run_id")
    private UUID researchRunId;

    @Column(name = "workflow_definition_id", nullable = false)
    private UUID workflowDefinitionId;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(nullable = false, length = 160)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private WorkflowRunStatus status;

    @Column(name = "budget_max_tasks", nullable = false)
    private int budgetMaxTasks;

    @Column(name = "budget_max_duration_seconds", nullable = false)
    private int budgetMaxDurationSeconds;

    @Column(name = "tasks_total", nullable = false)
    private int tasksTotal;

    @Column(name = "tasks_completed", nullable = false)
    private int tasksCompleted;

    @Column(name = "tasks_failed", nullable = false)
    private int tasksFailed;

    @Column(name = "tasks_cancelled", nullable = false)
    private int tasksCancelled;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected WorkflowRunEntity() {
    }

    public WorkflowRunEntity(
            UUID id,
            UUID researchRunId,
            UUID workflowDefinitionId,
            UUID ownerId,
            String name,
            WorkflowRunStatus status,
            int budgetMaxTasks,
            int budgetMaxDurationSeconds,
            int tasksTotal) {
        this.id = id;
        this.researchRunId = researchRunId;
        this.workflowDefinitionId = workflowDefinitionId;
        this.ownerId = ownerId;
        this.name = name;
        this.status = status;
        this.budgetMaxTasks = budgetMaxTasks;
        this.budgetMaxDurationSeconds = budgetMaxDurationSeconds;
        this.tasksTotal = tasksTotal;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getResearchRunId() {
        return researchRunId;
    }

    public UUID getWorkflowDefinitionId() {
        return workflowDefinitionId;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public String getName() {
        return name;
    }

    public WorkflowRunStatus getStatus() {
        return status;
    }

    public void setStatus(WorkflowRunStatus status) {
        this.status = status;
    }

    public int getBudgetMaxTasks() {
        return budgetMaxTasks;
    }

    public int getBudgetMaxDurationSeconds() {
        return budgetMaxDurationSeconds;
    }

    public int getTasksTotal() {
        return tasksTotal;
    }

    public int getTasksCompleted() {
        return tasksCompleted;
    }

    public void setTasksCompleted(int tasksCompleted) {
        this.tasksCompleted = tasksCompleted;
    }

    public int getTasksFailed() {
        return tasksFailed;
    }

    public void setTasksFailed(int tasksFailed) {
        this.tasksFailed = tasksFailed;
    }

    public int getTasksCancelled() {
        return tasksCancelled;
    }

    public void setTasksCancelled(int tasksCancelled) {
        this.tasksCancelled = tasksCancelled;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(Instant startedAt) {
        this.startedAt = startedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(Instant completedAt) {
        this.completedAt = completedAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
