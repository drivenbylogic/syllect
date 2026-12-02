package com.syllect.intelligence.api;

import com.syllect.intelligence.api.dto.AiDtos.AiEvaluationResponse;
import com.syllect.intelligence.api.dto.AiDtos.AiPlanResponse;
import com.syllect.intelligence.api.dto.AiDtos.AiUsageResponse;
import com.syllect.intelligence.api.dto.AiDtos.AiUsageSummaryResponse;
import com.syllect.intelligence.api.dto.AiDtos.CreateAiPlanRequest;
import com.syllect.intelligence.api.dto.AiDtos.ExtractDocumentClaimsRequest;
import com.syllect.intelligence.api.security.SyllectUserPrincipal;
import com.syllect.intelligence.infrastructure.persistence.AiPlanRepository;
import com.syllect.intelligence.infrastructure.persistence.AiUsageMetricEntity;
import com.syllect.intelligence.infrastructure.persistence.AiUsageMetricRepository;
import com.syllect.intelligence.platform.ai.service.AiEvaluatorService;
import com.syllect.intelligence.platform.ai.service.AiExtractionService;
import com.syllect.intelligence.platform.ai.service.AiExtractionService.ExtractionOutcome;
import com.syllect.intelligence.platform.ai.service.AiPlannerService;
import com.syllect.intelligence.platform.ai.service.AiPlannerService.AiPlanOutcome;
import com.syllect.intelligence.platform.ai.service.EvidenceAnalystService;
import com.syllect.intelligence.platform.ai.service.EvidenceAnalystService.EntityIntelligenceReport;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai")
public class AiController {

    private final AiPlannerService plannerService;
    private final AiExtractionService extractionService;
    private final EvidenceAnalystService analystService;
    private final AiEvaluatorService evaluatorService;
    private final AiPlanRepository planRepository;
    private final AiUsageMetricRepository usageRepository;

    public AiController(
            AiPlannerService plannerService,
            AiExtractionService extractionService,
            EvidenceAnalystService analystService,
            AiEvaluatorService evaluatorService,
            AiPlanRepository planRepository,
            AiUsageMetricRepository usageRepository) {
        this.plannerService = plannerService;
        this.extractionService = extractionService;
        this.analystService = analystService;
        this.evaluatorService = evaluatorService;
        this.planRepository = planRepository;
        this.usageRepository = usageRepository;
    }

    @PostMapping("/plan")
    public ResponseEntity<AiPlanResponse> createPlan(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @Valid @RequestBody CreateAiPlanRequest request) {
        AiPlanOutcome outcome = plannerService.createPlan(
                principal.getId(),
                request.researchRunId(),
                request.objective(),
                request.outcomeProfile(),
                request.execute()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(AiPlanResponse.from(outcome.plan()));
    }

    @GetMapping("/plans")
    public List<AiPlanResponse> listPlans(@AuthenticationPrincipal SyllectUserPrincipal principal) {
        return planRepository.findTop25ByOwnerIdOrderByCreatedAtDesc(principal.getId()).stream()
                .map(AiPlanResponse::from)
                .toList();
    }

    @GetMapping("/usage")
    public AiUsageSummaryResponse getUsage(@AuthenticationPrincipal SyllectUserPrincipal principal) {
        List<AiUsageMetricEntity> metrics = usageRepository.findTop50ByOwnerIdOrderByCreatedAtDesc(principal.getId());
        int inTokens = metrics.stream().mapToInt(AiUsageMetricEntity::getInputTokens).sum();
        int outTokens = metrics.stream().mapToInt(AiUsageMetricEntity::getOutputTokens).sum();
        double cost = metrics.stream().mapToDouble(AiUsageMetricEntity::getEstimatedCostUsd).sum();
        return new AiUsageSummaryResponse(
                metrics.size(),
                inTokens,
                outTokens,
                cost,
                metrics.stream().map(AiUsageResponse::from).toList()
        );
    }

    @GetMapping("/evaluations")
    public List<AiEvaluationResponse> listEvaluations(@AuthenticationPrincipal SyllectUserPrincipal principal) {
        return evaluatorService.listRecent(principal.getId()).stream()
                .map(AiEvaluationResponse::from)
                .toList();
    }

    @PostMapping("/documents/{documentId}/extract")
    public Map<String, Object> extractDocumentClaims(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @PathVariable UUID documentId,
            @Valid @RequestBody ExtractDocumentClaimsRequest request) {
        ExtractionOutcome outcome = extractionService.extractClaimsFromDocument(
                principal.getId(), documentId, request.entityId());
        return Map.of(
                "createdClaimsCount", outcome.claims().size(),
                "ungroundedRejected", outcome.ungroundedRejected(),
                "usedFallback", outcome.usedFallback()
        );
    }

    @PostMapping("/entities/{entityId}/analyze")
    public EntityIntelligenceReport analyzeEntity(
            @AuthenticationPrincipal SyllectUserPrincipal principal,
            @PathVariable UUID entityId) {
        return analystService.analyzeEntity(principal.getId(), entityId);
    }
}
