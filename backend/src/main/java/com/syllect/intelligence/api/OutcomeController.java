package com.syllect.intelligence.api;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.syllect.intelligence.api.dto.PageResponse;
import com.syllect.intelligence.api.dto.WorkflowDtos.WorkflowRunSummaryResponse;
import com.syllect.intelligence.api.security.SyllectUserPrincipal;
import com.syllect.intelligence.infrastructure.persistence.OutcomeResultEntity;
import com.syllect.intelligence.infrastructure.persistence.WorkflowRunEntity;
import com.syllect.intelligence.outcome.OutcomeExecutionService;
import com.syllect.intelligence.outcome.OutcomeModuleDescriptor;
import com.syllect.intelligence.outcome.OutcomeModuleRegistry;
import jakarta.validation.constraints.NotBlank;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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
public class OutcomeController {

    private static final TypeReference<List<Object>> LIST_TYPE = new TypeReference<>() {};
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};

    private final OutcomeModuleRegistry moduleRegistry;
    private final OutcomeExecutionService executionService;
    private final ObjectMapper objectMapper;

    public OutcomeController(
            OutcomeModuleRegistry moduleRegistry,
            OutcomeExecutionService executionService,
            ObjectMapper objectMapper) {
        this.moduleRegistry = moduleRegistry;
        this.executionService = executionService;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/outcome-modules")
    public Collection<OutcomeModuleDescriptor> listModules() {
        return moduleRegistry.listDescriptors();
    }

    @PostMapping("/outcome-modules/{moduleId}/run")
    public ResponseEntity<WorkflowRunSummaryResponse> startModuleWorkflow(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @PathVariable String moduleId,
            @RequestBody StartOutcomeWorkflowRequest request) {
        String objective = request.objective() != null ? request.objective() : "";
        WorkflowRunEntity run = executionService.startModuleWorkflow(
                principal.getId(),
                request.researchRunId(),
                moduleId,
                objective,
                request.inputs()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(WorkflowRunSummaryResponse.from(run));
    }

    @PostMapping("/outcome-modules/{moduleId}/evaluate/{entityId}")
    public ResponseEntity<OutcomeResultResponse> evaluateEntity(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @PathVariable String moduleId,
            @PathVariable UUID entityId,
            @RequestBody(required = false) EvaluateEntityRequest request) {
        OutcomeResultEntity saved = executionService.evaluateEntity(
                principal.getId(),
                moduleId,
                entityId,
                request != null ? request.researchRunId() : null,
                request != null ? request.workflowRunId() : null,
                request != null ? request.inputs() : Map.of()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(OutcomeResultResponse.from(saved, objectMapper));
    }

    @GetMapping("/outcome-results")
    public PageResponse<OutcomeResultResponse> listResults(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Direction.DESC, "createdAt")
        );
        return PageResponse.from(
                executionService.listResults(principal.getId(), pageable),
                entity -> OutcomeResultResponse.from(entity, objectMapper)
        );
    }

    public record StartOutcomeWorkflowRequest(
            @NotBlank String objective,
            UUID researchRunId,
            Map<String, Object> inputs) {
    }

    public record EvaluateEntityRequest(
            UUID researchRunId,
            UUID workflowRunId,
            Map<String, Object> inputs) {
    }

    public record OutcomeResultResponse(
            UUID id,
            UUID researchRunId,
            UUID workflowRunId,
            UUID entityId,
            String outcomeModuleId,
            String outcomeModuleVersion,
            String schemaVersion,
            String qualificationLabel,
            double score,
            List<Object> observations,
            List<Object> inferences,
            List<Object> recommendations,
            List<Object> evidenceIds,
            Map<String, Object> structuredOutput,
            Instant createdAt) {

        public static OutcomeResultResponse from(OutcomeResultEntity e, ObjectMapper mapper) {
            return new OutcomeResultResponse(
                    e.getId(),
                    e.getResearchRunId(),
                    e.getWorkflowRunId(),
                    e.getEntityId(),
                    e.getOutcomeModuleId(),
                    e.getOutcomeModuleVersion(),
                    e.getSchemaVersion(),
                    e.getQualificationLabel(),
                    e.getScore(),
                    readList(e.getObservationsJson(), mapper),
                    readList(e.getInferencesJson(), mapper),
                    readList(e.getRecommendationsJson(), mapper),
                    readList(e.getEvidenceIdsJson(), mapper),
                    readMap(e.getOutputJson(), mapper),
                    e.getCreatedAt()
            );
        }

        private static List<Object> readList(String json, ObjectMapper mapper) {
            try {
                return mapper.readValue(json, LIST_TYPE);
            } catch (Exception ex) {
                return List.of();
            }
        }

        private static Map<String, Object> readMap(String json, ObjectMapper mapper) {
            try {
                return mapper.readValue(json, MAP_TYPE);
            } catch (Exception ex) {
                return Map.of();
            }
        }
    }
}
