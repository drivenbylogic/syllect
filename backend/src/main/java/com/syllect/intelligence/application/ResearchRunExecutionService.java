package com.syllect.intelligence.application;

import com.syllect.intelligence.infrastructure.persistence.ResearchRunEntity;
import com.syllect.intelligence.infrastructure.persistence.ResearchRunRepository;
import com.syllect.intelligence.infrastructure.persistence.WorkflowRunEntity;
import com.syllect.intelligence.platform.workflow.ConditionType;
import com.syllect.intelligence.platform.workflow.WorkflowDefinitionSpec;
import com.syllect.intelligence.platform.workflow.WorkflowDefinitionSpec.WorkflowNodeSpec;
import com.syllect.intelligence.platform.workflow.WorkflowService;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Launches end-to-end research pipeline workflows for ResearchRun records.
 */
@Service
public class ResearchRunExecutionService {

    private final ResearchRunService researchRunService;
    private final ResearchRunRepository researchRunRepository;
    private final WorkflowService workflowService;

    public ResearchRunExecutionService(
            ResearchRunService researchRunService,
            ResearchRunRepository researchRunRepository,
            WorkflowService workflowService) {
        this.researchRunService = researchRunService;
        this.researchRunRepository = researchRunRepository;
        this.workflowService = workflowService;
    }

    @Transactional
    public ExecutionLaunch executeRun(UUID runId, UUID ownerId) {
        ResearchRunEntity run = researchRunService.getOwned(runId, ownerId);
        if (run.getStatus() == ResearchRunStatus.RUNNING) {
            throw new ConflictException("Research run is already running");
        }

        run.setStatus(ResearchRunStatus.RUNNING);
        ResearchRunEntity updated = researchRunRepository.save(run);

        WorkflowDefinitionSpec spec = new WorkflowDefinitionSpec(
                "Research Run: " + truncate(run.getObjective(), 80),
                1,
                List.of(new WorkflowNodeSpec(
                        "pipeline",
                        "research.pipeline",
                        Map.of(
                                "researchRunId", run.getId().toString(),
                                "objective", run.getObjective(),
                                "outcomeProfile", run.getOutcomeProfile(),
                                "maxSources", 5
                        ),
                        List.of(),
                        ConditionType.ON_ALL_SUCCESS,
                        180,
                        0,
                        false
                )),
                1,
                240
        );

        WorkflowRunEntity workflow = workflowService.createAndStart(ownerId, run.getId(), spec);
        return new ExecutionLaunch(updated, workflow.getId());
    }

    private String truncate(String text, int max) {
        if (text == null) {
            return "";
        }
        String trimmed = text.trim();
        return trimmed.length() <= max ? trimmed : trimmed.substring(0, max) + "...";
    }

    public record ExecutionLaunch(ResearchRunEntity run, UUID workflowRunId) {
    }
}
