package com.syllect.intelligence.platform.policy;

import com.syllect.intelligence.infrastructure.persistence.AiUsageMetricEntity;
import com.syllect.intelligence.infrastructure.persistence.AiUsageMetricRepository;
import com.syllect.intelligence.infrastructure.persistence.WorkflowRunEntity;
import com.syllect.intelligence.infrastructure.persistence.WorkflowRunRepository;
import com.syllect.intelligence.platform.workflow.WorkflowRunStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * Enforces kill switches and per-user quotas for workflows, AI calls, and web acquisition.
 */
@Service
public class GovernanceService {

    private final GovernanceProperties properties;
    private final WorkflowRunRepository workflowRunRepository;
    private final AiUsageMetricRepository aiUsageRepository;

    public GovernanceService(
            GovernanceProperties properties,
            WorkflowRunRepository workflowRunRepository,
            AiUsageMetricRepository aiUsageRepository) {
        this.properties = properties;
        this.workflowRunRepository = workflowRunRepository;
        this.aiUsageRepository = aiUsageRepository;
    }

    public void assertAcquisitionAllowed() {
        if (!properties.isAcquisitionEnabled()) {
            throw new GovernanceException(
                    HttpStatus.SERVICE_UNAVAILABLE, "Web acquisition is disabled by operator kill switch");
        }
    }

    public void assertAiAllowed(UUID ownerId) {
        if (!properties.isAiEnabled()) {
            throw new GovernanceException(
                    HttpStatus.SERVICE_UNAVAILABLE, "AI services are disabled by operator kill switch");
        }
        if (ownerId == null) {
            return;
        }
        List<AiUsageMetricEntity> recent = aiUsageRepository.findTop50ByOwnerIdOrderByCreatedAtDesc(ownerId);
        Instant oneHourAgo = Instant.now().minusSeconds(3600);
        Instant oneDayAgo = Instant.now().minusSeconds(86400);

        long callsLastHour = recent.stream()
                .filter(m -> m.getCreatedAt().isAfter(oneHourAgo) && !"FALLBACK".equals(m.getStatus()))
                .count();
        if (callsLastHour >= properties.getMaxAiCallsPerUserPerHour()) {
            throw new GovernanceException(HttpStatus.TOO_MANY_REQUESTS, "Hourly AI call quota exceeded");
        }

        double costLastDay = recent.stream()
                .filter(m -> m.getCreatedAt().isAfter(oneDayAgo))
                .mapToDouble(AiUsageMetricEntity::getEstimatedCostUsd)
                .sum();
        if (costLastDay >= properties.getMaxAiCostPerUserPerDayUsd()) {
            throw new GovernanceException(HttpStatus.TOO_MANY_REQUESTS, "Daily AI cost budget exceeded");
        }
    }

    public void assertWorkflowQuota(UUID ownerId) {
        List<WorkflowRunEntity> runs = workflowRunRepository
                .findByOwnerId(ownerId, PageRequest.of(0, 50))
                .getContent();
        long activeCount = runs.stream()
                .filter(r -> r.getStatus() == WorkflowRunStatus.PENDING || r.getStatus() == WorkflowRunStatus.RUNNING)
                .count();
        if (activeCount >= properties.getMaxActiveWorkflowsPerUser()) {
            throw new GovernanceException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Active workflow quota exceeded (max " + properties.getMaxActiveWorkflowsPerUser() + ")");
        }
    }
}
