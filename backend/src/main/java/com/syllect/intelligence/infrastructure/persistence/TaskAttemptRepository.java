package com.syllect.intelligence.infrastructure.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TaskAttemptRepository extends JpaRepository<TaskAttemptEntity, UUID> {

    List<TaskAttemptEntity> findByTaskRunIdOrderByAttemptNumberAsc(UUID taskRunId);
}
