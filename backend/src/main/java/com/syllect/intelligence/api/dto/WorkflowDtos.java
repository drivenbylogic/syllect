package com.syllect.intelligence.api.dto;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.syllect.intelligence.infrastructure.persistence.TaskRunEntity;
import com.syllect.intelligence.infrastructure.persistence.WorkflowExecutionLogEntity;
import com.syllect.intelligence.infrastructure.persistence.WorkflowRunEntity;
import com.syllect.intelligence.platform.workflow.ConditionType;
import com.syllect.intelligence.platform.workflow.TaskStatus;
import com.syllect.intelligence.platform.workflow.WorkflowDefinitionSpec.WorkflowNodeSpec;
import com.syllect.intelligence.platform.workflow.WorkflowRunStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class WorkflowDtos {

    private static final TypeReference<List<String>> LIST_TYPE = new TypeReference<>() {};
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};

    private WorkflowDtos() {
    }

    public record CreateWorkflowRequest(
            @NotBlank @Size(min = 2, max = 160) String name,
            Integer version,
            UUID researchRunId,
            Integer budgetMaxTasks,
            Integer budgetMaxDurationSeconds,
            @NotEmpty List<WorkflowNodeSpec> nodes) {
    }

    public record WorkflowRunSummaryResponse(
            UUID id,
            UUID researchRunId,
            String name,
            WorkflowRunStatus status,
            int tasksTotal,
            int tasksCompleted,
            int tasksFailed,
            int tasksCancelled,
            int budgetMaxTasks,
            int budgetMaxDurationSeconds,
            Instant createdAt,
            Instant startedAt,
            Instant completedAt,
            Instant updatedAt) {

        public static WorkflowRunSummaryResponse from(WorkflowRunEntity entity) {
            return new WorkflowRunSummaryResponse(
                    entity.getId(),
                    entity.getResearchRunId(),
                    entity.getName(),
                    entity.getStatus(),
                    entity.getTasksTotal(),
                    entity.getTasksCompleted(),
                    entity.getTasksFailed(),
                    entity.getTasksCancelled(),
                    entity.getBudgetMaxTasks(),
                    entity.getBudgetMaxDurationSeconds(),
                    entity.getCreatedAt(),
                    entity.getStartedAt(),
                    entity.getCompletedAt(),
                    entity.getUpdatedAt()
            );
        }
    }

    public record TaskRunResponse(
            UUID id,
            String nodeKey,
            String capabilityId,
            String capabilityVersion,
            TaskStatus status,
            List<String> dependsOn,
            ConditionType conditionType,
            int attemptCount,
            int maxRetries,
            int timeoutSeconds,
            Map<String, Object> output,
            String lastError,
            Instant startedAt,
            Instant completedAt) {

        public static TaskRunResponse from(TaskRunEntity entity, ObjectMapper objectMapper) {
            return new TaskRunResponse(
                    entity.getId(),
                    entity.getNodeKey(),
                    entity.getCapabilityId(),
                    entity.getCapabilityVersion(),
                    entity.getStatus(),
                    readList(entity.getDependsOnJson(), objectMapper),
                    entity.getConditionType(),
                    entity.getAttemptCount(),
                    entity.getMaxRetries(),
                    entity.getTimeoutSeconds(),
                    readMap(entity.getOutputJson(), objectMapper),
                    entity.getLastError(),
                    entity.getStartedAt(),
                    entity.getCompletedAt()
            );
        }
    }

    public record WorkflowRunDetailResponse(
            UUID id,
            UUID researchRunId,
            String name,
            WorkflowRunStatus status,
            int tasksTotal,
            int tasksCompleted,
            int tasksFailed,
            int tasksCancelled,
            int budgetMaxTasks,
            int budgetMaxDurationSeconds,
            Instant createdAt,
            Instant startedAt,
            Instant completedAt,
            Instant updatedAt,
            List<TaskRunResponse> tasks) {

        public static WorkflowRunDetailResponse from(
                WorkflowRunEntity entity,
                List<TaskRunEntity> tasks,
                ObjectMapper objectMapper) {
            return new WorkflowRunDetailResponse(
                    entity.getId(),
                    entity.getResearchRunId(),
                    entity.getName(),
                    entity.getStatus(),
                    entity.getTasksTotal(),
                    entity.getTasksCompleted(),
                    entity.getTasksFailed(),
                    entity.getTasksCancelled(),
                    entity.getBudgetMaxTasks(),
                    entity.getBudgetMaxDurationSeconds(),
                    entity.getCreatedAt(),
                    entity.getStartedAt(),
                    entity.getCompletedAt(),
                    entity.getUpdatedAt(),
                    tasks.stream().map(t -> TaskRunResponse.from(t, objectMapper)).toList()
            );
        }
    }

    public record WorkflowLogResponse(
            UUID id,
            UUID taskRunId,
            String level,
            String message,
            Instant createdAt) {

        public static WorkflowLogResponse from(WorkflowExecutionLogEntity entity) {
            return new WorkflowLogResponse(
                    entity.getId(),
                    entity.getTaskRunId(),
                    entity.getLevel(),
                    entity.getMessage(),
                    entity.getCreatedAt()
            );
        }
    }

    private static List<String> readList(String json, ObjectMapper mapper) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return mapper.readValue(json, LIST_TYPE);
        } catch (Exception e) {
            return List.of();
        }
    }

    private static Map<String, Object> readMap(String json, ObjectMapper mapper) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return mapper.readValue(json, MAP_TYPE);
        } catch (Exception e) {
            return null;
        }
    }
}
