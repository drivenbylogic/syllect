package com.syllect.intelligence.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.syllect.intelligence.api.dto.PageResponse;
import com.syllect.intelligence.api.dto.WorkflowDtos.CreateWorkflowRequest;
import com.syllect.intelligence.api.dto.WorkflowDtos.WorkflowLogResponse;
import com.syllect.intelligence.api.dto.WorkflowDtos.WorkflowRunDetailResponse;
import com.syllect.intelligence.api.dto.WorkflowDtos.WorkflowRunSummaryResponse;
import com.syllect.intelligence.api.security.SyllectUserPrincipal;
import com.syllect.intelligence.infrastructure.persistence.TaskRunEntity;
import com.syllect.intelligence.infrastructure.persistence.WorkflowRunEntity;
import com.syllect.intelligence.platform.workflow.WorkflowDefinitionSpec;
import com.syllect.intelligence.platform.workflow.WorkflowService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/workflows")
public class WorkflowController {

    private static final int MAX_PAGE_SIZE = 100;

    private final WorkflowService workflowService;
    private final ObjectMapper objectMapper;

    public WorkflowController(WorkflowService workflowService, ObjectMapper objectMapper) {
        this.workflowService = workflowService;
        this.objectMapper = objectMapper;
    }

    @PostMapping
    public ResponseEntity<WorkflowRunDetailResponse> create(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @Valid @RequestBody CreateWorkflowRequest request) {
        WorkflowDefinitionSpec spec = new WorkflowDefinitionSpec(
                request.name(),
                request.version(),
                request.nodes(),
                request.budgetMaxTasks(),
                request.budgetMaxDurationSeconds()
        );
        WorkflowRunEntity run = workflowService.createAndStart(principal.getId(), request.researchRunId(), spec);
        List<TaskRunEntity> tasks = workflowService.getTasks(run.getId());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(WorkflowRunDetailResponse.from(run, tasks, objectMapper));
    }

    @GetMapping
    public PageResponse<WorkflowRunSummaryResponse> list(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                Sort.by(Sort.Direction.DESC, "createdAt")
        );
        Page<WorkflowRunEntity> result = workflowService.listForOwner(principal.getId(), pageable);
        return PageResponse.from(result, WorkflowRunSummaryResponse::from);
    }

    @GetMapping("/{workflowRunId}")
    public WorkflowRunDetailResponse get(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @PathVariable UUID workflowRunId) {
        WorkflowRunEntity run = workflowService.getOwned(workflowRunId, principal.getId());
        List<TaskRunEntity> tasks = workflowService.getTasks(run.getId());
        return WorkflowRunDetailResponse.from(run, tasks, objectMapper);
    }

    @GetMapping("/{workflowRunId}/logs")
    public List<WorkflowLogResponse> logs(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @PathVariable UUID workflowRunId) {
        return workflowService.getLogs(workflowRunId, principal.getId()).stream()
                .map(WorkflowLogResponse::from)
                .toList();
    }

    @PostMapping("/{workflowRunId}/cancel")
    public WorkflowRunDetailResponse cancel(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @PathVariable UUID workflowRunId) {
        WorkflowRunEntity run = workflowService.cancel(workflowRunId, principal.getId());
        List<TaskRunEntity> tasks = workflowService.getTasks(run.getId());
        return WorkflowRunDetailResponse.from(run, tasks, objectMapper);
    }
}
