package com.syllect.intelligence.api;

import com.syllect.intelligence.api.dto.PageResponse;
import com.syllect.intelligence.api.dto.ProjectDtos.CreateProjectRequest;
import com.syllect.intelligence.api.dto.ProjectDtos.ProjectResponse;
import com.syllect.intelligence.api.dto.ProjectDtos.UpdateProjectRequest;
import com.syllect.intelligence.api.security.SyllectUserPrincipal;
import com.syllect.intelligence.application.ProjectService;
import com.syllect.intelligence.application.ProjectStatus;
import com.syllect.intelligence.infrastructure.persistence.ProjectEntity;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/projects")
public class ProjectController {

    private static final int MAX_PAGE_SIZE = 100;

    private final ProjectService projectService;

    public ProjectController(ProjectService projectService) {
        this.projectService = projectService;
    }

    @GetMapping
    public PageResponse<ProjectResponse> list(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @RequestParam(required = false) ProjectStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                Sort.by(Sort.Direction.DESC, "updatedAt")
        );
        Page<ProjectEntity> result = projectService.listForOwner(principal.getId(), status, pageable);
        return PageResponse.from(result, ProjectResponse::from);
    }

    @PostMapping
    public ResponseEntity<ProjectResponse> create(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @Valid @RequestBody CreateProjectRequest request) {
        ProjectEntity created = projectService.create(
                principal.getId(),
                request.name(),
                request.description(),
                request.objective()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(ProjectResponse.from(created));
    }

    @GetMapping("/{projectId}")
    public ProjectResponse get(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @PathVariable UUID projectId) {
        return ProjectResponse.from(projectService.getOwned(projectId, principal.getId()));
    }

    @PutMapping("/{projectId}")
    public ProjectResponse update(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @PathVariable UUID projectId,
            @Valid @RequestBody UpdateProjectRequest request) {
        ProjectEntity updated = projectService.update(
                projectId,
                principal.getId(),
                request.name(),
                request.description(),
                request.objective(),
                request.status()
        );
        return ProjectResponse.from(updated);
    }

    @DeleteMapping("/{projectId}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @PathVariable UUID projectId) {
        projectService.delete(projectId, principal.getId());
        return ResponseEntity.noContent().build();
    }
}
