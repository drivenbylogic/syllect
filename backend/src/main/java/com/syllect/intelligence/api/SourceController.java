package com.syllect.intelligence.api;

import com.syllect.intelligence.api.dto.PageResponse;
import com.syllect.intelligence.api.dto.SourceResponse;
import com.syllect.intelligence.api.security.SyllectUserPrincipal;
import com.syllect.intelligence.application.ResourceNotFoundException;
import com.syllect.intelligence.infrastructure.persistence.SourceEntity;
import com.syllect.intelligence.infrastructure.persistence.SourceRepository;
import com.syllect.intelligence.platform.source.SourceStatus;
import com.syllect.intelligence.platform.workflow.WorkflowService;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class SourceController {

    private static final int MAX_PAGE_SIZE = 100;

    private final SourceRepository sourceRepository;
    private final WorkflowService workflowService;

    public SourceController(SourceRepository sourceRepository, WorkflowService workflowService) {
        this.sourceRepository = sourceRepository;
        this.workflowService = workflowService;
    }

    @GetMapping("/sources")
    public PageResponse<SourceResponse> list(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @RequestParam(required = false) SourceStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                Sort.by(Sort.Direction.DESC, "createdAt")
        );
        Page<SourceEntity> result = status != null
                ? sourceRepository.findByOwnerIdAndStatus(principal.getId(), status, pageable)
                : sourceRepository.findByOwnerId(principal.getId(), pageable);
        return PageResponse.from(result, SourceResponse::from);
    }

    @GetMapping("/sources/{sourceId}")
    public SourceResponse get(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @PathVariable UUID sourceId) {
        SourceEntity entity = sourceRepository.findByIdAndOwnerId(sourceId, principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Source not found"));
        return SourceResponse.from(entity);
    }

    @GetMapping("/workflows/{workflowRunId}/sources")
    public List<SourceResponse> listByWorkflow(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @PathVariable UUID workflowRunId) {
        workflowService.getOwned(workflowRunId, principal.getId());
        return sourceRepository.findByWorkflowRunIdAndOwnerIdOrderByCreatedAtDesc(workflowRunId, principal.getId())
                .stream()
                .map(SourceResponse::from)
                .toList();
    }
}
