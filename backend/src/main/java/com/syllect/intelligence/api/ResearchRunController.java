package com.syllect.intelligence.api;

import com.syllect.intelligence.api.dto.PageResponse;
import com.syllect.intelligence.api.dto.ResearchRunDtos.CreateRunRequest;
import com.syllect.intelligence.api.dto.ResearchRunDtos.ExecuteRunResponse;
import com.syllect.intelligence.api.dto.ResearchRunDtos.OutcomeProfileResponse;
import com.syllect.intelligence.api.dto.ResearchRunDtos.ResearchRunResponse;
import com.syllect.intelligence.api.security.SyllectUserPrincipal;
import com.syllect.intelligence.application.OutcomeProfile;
import com.syllect.intelligence.application.ResearchRunExecutionService;
import com.syllect.intelligence.application.ResearchRunExecutionService.ExecutionLaunch;
import com.syllect.intelligence.application.ResearchRunService;
import com.syllect.intelligence.infrastructure.persistence.ResearchRunEntity;
import jakarta.validation.Valid;
import java.util.Arrays;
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
@RequestMapping("/api")
public class ResearchRunController {

    private static final int MAX_PAGE_SIZE = 100;

    private final ResearchRunService researchRunService;
    private final ResearchRunExecutionService executionService;

    public ResearchRunController(
            ResearchRunService researchRunService,
            ResearchRunExecutionService executionService) {
        this.researchRunService = researchRunService;
        this.executionService = executionService;
    }

    @GetMapping("/outcome-profiles")
    public List<OutcomeProfileResponse> listOutcomeProfiles() {
        return Arrays.stream(OutcomeProfile.values())
                .map(OutcomeProfileResponse::from)
                .toList();
    }

    @GetMapping("/projects/{projectId}/runs")
    public PageResponse<ResearchRunResponse> listByProject(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @PathVariable UUID projectId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = defaultPageable(page, size);
        Page<ResearchRunEntity> result = researchRunService.listByProject(projectId, principal.getId(), pageable);
        return PageResponse.from(result, ResearchRunResponse::from);
    }

    @PostMapping("/projects/{projectId}/runs")
    public ResponseEntity<ResearchRunResponse> create(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @PathVariable UUID projectId,
            @Valid @RequestBody CreateRunRequest request) {
        ResearchRunEntity created = researchRunService.create(
                projectId,
                principal.getId(),
                request.objective(),
                request.outcomeProfile()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(ResearchRunResponse.from(created));
    }

    @GetMapping("/runs")
    public PageResponse<ResearchRunResponse> listAll(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = defaultPageable(page, size);
        Page<ResearchRunEntity> result = researchRunService.listForOwner(principal.getId(), pageable);
        return PageResponse.from(result, ResearchRunResponse::from);
    }

    @GetMapping("/runs/{runId}")
    public ResearchRunResponse get(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @PathVariable UUID runId) {
        return ResearchRunResponse.from(researchRunService.getOwned(runId, principal.getId()));
    }

    @PostMapping("/runs/{runId}/execute")
    public ResponseEntity<ExecuteRunResponse> execute(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @PathVariable UUID runId) {
        ExecutionLaunch launched = executionService.executeRun(runId, principal.getId());
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(
                new ExecuteRunResponse(ResearchRunResponse.from(launched.run()), launched.workflowRunId())
        );
    }

    private Pageable defaultPageable(int page, int size) {
        return PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                Sort.by(Sort.Direction.DESC, "createdAt")
        );
    }
}
