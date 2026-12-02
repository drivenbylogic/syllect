package com.syllect.intelligence.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.syllect.intelligence.api.dto.PageResponse;
import com.syllect.intelligence.api.dto.ResultsDtos.QualificationResultDetailResponse;
import com.syllect.intelligence.api.dto.ResultsDtos.QualificationResultSummaryResponse;
import com.syllect.intelligence.api.dto.ResultsDtos.QualifyEntityRequest;
import com.syllect.intelligence.api.dto.ResultsDtos.ReviewResultRequest;
import com.syllect.intelligence.api.security.SyllectUserPrincipal;
import com.syllect.intelligence.infrastructure.persistence.QualificationResultEntity;
import com.syllect.intelligence.platform.analysis.QualificationResultService;
import com.syllect.intelligence.platform.analysis.QualificationResultService.ResultWithEntity;
import com.syllect.intelligence.platform.analysis.QualificationResultService.RunSummary;
import com.syllect.intelligence.platform.analysis.QualificationStatus;
import com.syllect.intelligence.platform.analysis.ReviewStatus;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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
@RequestMapping("/api/results")
public class ResultsController {

    private static final int MAX_PAGE_SIZE = 100;

    private final QualificationResultService resultService;
    private final ObjectMapper objectMapper;

    public ResultsController(QualificationResultService resultService, ObjectMapper objectMapper) {
        this.resultService = resultService;
        this.objectMapper = objectMapper;
    }

    @PostMapping("/qualify")
    public ResponseEntity<QualificationResultDetailResponse> qualify(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @Valid @RequestBody QualifyEntityRequest request) {
        QualificationResultEntity saved = resultService.qualifyEntity(
                principal.getId(),
                request.entityId(),
                request.outcomeModuleId(),
                request.researchRunId(),
                request.workflowRunId(),
                request.customWeights(),
                Boolean.TRUE.equals(request.strictHardFilters())
        );
        ResultWithEntity withEntity = resultService.getOwned(saved.getId(), principal.getId());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(QualificationResultDetailResponse.from(
                        withEntity, resultService.getAuditTrail(saved.getId(), principal.getId()), objectMapper));
    }

    @GetMapping
    public PageResponse<QualificationResultSummaryResponse> list(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @RequestParam(required = false) String outcomeModuleId,
            @RequestParam(required = false) QualificationStatus qualificationStatus,
            @RequestParam(required = false) ReviewStatus reviewStatus,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Double minScore,
            @RequestParam(defaultValue = "score") String sortBy,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
        Page<ResultWithEntity> result = resultService.listFiltered(
                principal.getId(), outcomeModuleId, qualificationStatus, reviewStatus, search, minScore, sortBy, pageable);
        return PageResponse.from(result, QualificationResultSummaryResponse::from);
    }

    @GetMapping("/{resultId}")
    public QualificationResultDetailResponse get(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @PathVariable UUID resultId) {
        ResultWithEntity re = resultService.getOwned(resultId, principal.getId());
        return QualificationResultDetailResponse.from(
                re, resultService.getAuditTrail(resultId, principal.getId()), objectMapper);
    }

    @PostMapping("/{resultId}/review")
    public QualificationResultDetailResponse review(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @PathVariable UUID resultId,
            @Valid @RequestBody ReviewResultRequest request) {
        ResultWithEntity updated = resultService.reviewResult(
                principal.getId(), resultId, request.reviewStatus(), request.notes());
        return QualificationResultDetailResponse.from(
                updated, resultService.getAuditTrail(resultId, principal.getId()), objectMapper);
    }

    @GetMapping("/run-summary/{workflowRunId}")
    public RunSummary runSummary(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @PathVariable UUID workflowRunId) {
        return resultService.getRunSummary(principal.getId(), workflowRunId);
    }

    @GetMapping(value = "/export.csv", produces = "text/csv")
    public ResponseEntity<byte[]> exportCsv(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @RequestParam(required = false) String outcomeModuleId,
            @RequestParam(required = false) QualificationStatus qualificationStatus,
            @RequestParam(required = false) ReviewStatus reviewStatus,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Double minScore,
            @RequestParam(defaultValue = "score") String sortBy) {
        String csv = resultService.exportCsv(
                principal.getId(), outcomeModuleId, qualificationStatus, reviewStatus, search, minScore, sortBy);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"syllect-results.csv\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csv.getBytes(StandardCharsets.UTF_8));
    }

    @GetMapping(value = "/export.json", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<QualificationResultDetailResponse>> exportJson(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @RequestParam(required = false) String outcomeModuleId,
            @RequestParam(required = false) QualificationStatus qualificationStatus,
            @RequestParam(required = false) ReviewStatus reviewStatus,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Double minScore,
            @RequestParam(defaultValue = "score") String sortBy) {
        List<ResultWithEntity> rows = resultService.queryFilteredList(
                principal.getId(), outcomeModuleId, qualificationStatus, reviewStatus, search, minScore, sortBy);
        List<QualificationResultDetailResponse> body = rows.stream()
                .map(re -> QualificationResultDetailResponse.from(
                        re, resultService.getAuditTrail(re.result().getId(), principal.getId()), objectMapper))
                .toList();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"syllect-results.json\"")
                .body(body);
    }
}
