package com.syllect.intelligence.infrastructure.persistence;

import com.syllect.intelligence.platform.workflow.TaskStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TaskRunRepository extends JpaRepository<TaskRunEntity, UUID> {

    List<TaskRunEntity> findByWorkflowRunIdOrderByCreatedAtAsc(UUID workflowRunId);

    List<TaskRunEntity> findByWorkflowRunIdAndStatus(UUID workflowRunId, TaskStatus status);

    List<TaskRunEntity> findByStatusAndLeaseExpiresAtBefore(TaskStatus status, Instant cutoff);

    List<TaskRunEntity> findByStatus(TaskStatus status);
}
