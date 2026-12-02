package com.syllect.intelligence.infrastructure.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkflowExecutionLogRepository extends JpaRepository<WorkflowExecutionLogEntity, UUID> {

    List<WorkflowExecutionLogEntity> findByWorkflowRunIdOrderByCreatedAtAsc(UUID workflowRunId);
}
