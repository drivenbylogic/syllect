package com.syllect.intelligence.platform.analysis;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.syllect.intelligence.application.BadRequestException;
import com.syllect.intelligence.application.ResourceNotFoundException;
import com.syllect.intelligence.infrastructure.persistence.AiUsageMetricEntity;
import com.syllect.intelligence.infrastructure.persistence.AiUsageMetricRepository;
import com.syllect.intelligence.infrastructure.persistence.ClaimEntity;
import com.syllect.intelligence.infrastructure.persistence.EntityRecord;
import com.syllect.intelligence.infrastructure.persistence.EntityRepository;
import com.syllect.intelligence.infrastructure.persistence.QualificationResultEntity;
import com.syllect.intelligence.infrastructure.persistence.QualificationResultRepository;
import com.syllect.intelligence.infrastructure.persistence.QualificationReviewAuditEntity;
import com.syllect.intelligence.infrastructure.persistence.QualificationReviewAuditRepository;
import com.syllect.intelligence.infrastructure.persistence.SourceRepository;
import com.syllect.intelligence.infrastructure.persistence.WorkflowRunEntity;
import com.syllect.intelligence.platform.analysis.QualificationScoringService.ScoringOutcome;
import com.syllect.intelligence.platform.entity.EntityService;
import com.syllect.intelligence.platform.entity.EntityStatus;
import com.syllect.intelligence.platform.evidence.ClaimService;
import com.syllect.intelligence.platform.evidence.ClaimService.EvidenceLinkView;
import com.syllect.intelligence.platform.workflow.WorkflowService;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class QualificationResultService {

    private static final TypeReference<List<String>> STRING_LIST = new TypeReference<>() {};

    private final QualificationScoringService scoringService;
    private final QualificationResultRepository resultRepository;
    private final QualificationReviewAuditRepository auditRepository;
    private final EntityService entityService;
    private final EntityRepository entityRepository;
    private final ClaimService claimService;
    private final WorkflowService workflowService;
    private final SourceRepository sourceRepository;
    private final AiUsageMetricRepository aiUsageRepository;
    private final ObjectMapper objectMapper;

    public QualificationResultService(
            QualificationScoringService scoringService,
            QualificationResultRepository resultRepository,
            QualificationReviewAuditRepository auditRepository,
            EntityService entityService,
            EntityRepository entityRepository,
            ClaimService claimService,
            WorkflowService workflowService,
            SourceRepository sourceRepository,
            AiUsageMetricRepository aiUsageRepository,
            ObjectMapper objectMapper) {
        this.scoringService = scoringService;
        this.resultRepository = resultRepository;
        this.auditRepository = auditRepository;
        this.entityService = entityService;
        this.entityRepository = entityRepository;
        this.claimService = claimService;
        this.workflowService = workflowService;
        this.sourceRepository = sourceRepository;
        this.aiUsageRepository = aiUsageRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public QualificationResultEntity qualifyEntity(
            UUID ownerId,
            UUID entityId,
            String outcomeModuleId,
            UUID researchRunId,
            UUID workflowRunId,
            Map<String, Double> customWeights,
            boolean strictHardFilters) {
        EntityRecord entity = entityService.getOwned(entityId, ownerId);
        List<ClaimEntity> claims = claimService.listClaimsForEntity(ownerId, entityId);
        Map<UUID, List<EvidenceLinkView>> evidenceByClaimId = new LinkedHashMap<>();
        for (ClaimEntity c : claims) {
            evidenceByClaimId.put(c.getId(), claimService.getEvidenceForClaim(c.getId(), ownerId));
        }

        ScoringOutcome scored = scoringService.score(
                entity, outcomeModuleId, claims, evidenceByClaimId, customWeights, strictHardFilters);

        return resultRepository.save(new QualificationResultEntity(
                UUID.randomUUID(),
                ownerId,
                researchRunId,
                workflowRunId,
                entityId,
                outcomeModuleId,
                scored.scoreVersion(),
                scored.totalScore(),
                scored.qualificationStatus(),
                toJson(scored.exclusionReasons()),
                toJson(scored.scoreBreakdown()),
                toJson(scored.observations()),
                toJson(scored.inferences()),
                toJson(scored.recommendations()),
                toJson(scored.uncertaintyNotes()),
                toJson(scored.evidenceIds())
        ));
    }

    @Transactional(readOnly = true)
    public Page<ResultWithEntity> listFiltered(
            UUID ownerId,
            String outcomeModuleId,
            QualificationStatus qualificationStatus,
            ReviewStatus reviewStatus,
            String search,
            Double minScore,
            String sortBy,
            Pageable pageable) {
        List<ResultWithEntity> filtered = queryFilteredList(
                ownerId, outcomeModuleId, qualificationStatus, reviewStatus, search, minScore, sortBy);

        int start = (int) pageable.getOffset();
        if (start >= filtered.size()) {
            return new PageImpl<>(List.of(), pageable, filtered.size());
        }
        int end = Math.min(start + pageable.getPageSize(), filtered.size());
        return new PageImpl<>(filtered.subList(start, end), pageable, filtered.size());
    }

    @Transactional(readOnly = true)
    public List<ResultWithEntity> queryFilteredList(
            UUID ownerId,
            String outcomeModuleId,
            QualificationStatus qualificationStatus,
            ReviewStatus reviewStatus,
            String search,
            Double minScore,
            String sortBy) {
        List<QualificationResultEntity> all = resultRepository.findByOwnerIdOrderByTotalScoreDesc(ownerId);
        String needle = search != null && !search.isBlank() ? search.trim().toLowerCase(Locale.ROOT) : null;

        List<ResultWithEntity> matches = new ArrayList<>();
        for (QualificationResultEntity r : all) {
            EntityRecord entity = entityRepository.findByIdAndOwnerId(r.getEntityId(), ownerId).orElse(null);
            if (entity == null || entity.getStatus() == EntityStatus.MERGED) {
                continue;
            }
            if (outcomeModuleId != null && !outcomeModuleId.isBlank()
                    && !outcomeModuleId.equalsIgnoreCase(r.getOutcomeModuleId())) {
                continue;
            }
            if (qualificationStatus != null && r.getQualificationStatus() != qualificationStatus) {
                continue;
            }
            if (reviewStatus != null && r.getReviewStatus() != reviewStatus) {
                continue;
            }
            if (minScore != null && r.getTotalScore() < minScore) {
                continue;
            }
            if (needle != null) {
                String name = entity.getCanonicalName().toLowerCase(Locale.ROOT);
                String domain = entity.getPrimaryDomain() != null ? entity.getPrimaryDomain().toLowerCase(Locale.ROOT) : "";
                if (!name.contains(needle) && !domain.contains(needle)) {
                    continue;
                }
            }
            matches.add(new ResultWithEntity(r, entity));
        }

        Comparator<ResultWithEntity> comparator = switch (sortBy != null ? sortBy : "score") {
            case "updatedAt" -> Comparator.comparing((ResultWithEntity re) -> re.result().getUpdatedAt()).reversed();
            case "createdAt" -> Comparator.comparing((ResultWithEntity re) -> re.result().getCreatedAt()).reversed();
            default -> Comparator.comparingDouble((ResultWithEntity re) -> re.result().getTotalScore()).reversed();
        };
        matches.sort(comparator);
        return matches;
    }

    @Transactional(readOnly = true)
    public ResultWithEntity getOwned(UUID resultId, UUID ownerId) {
        QualificationResultEntity r = resultRepository.findByIdAndOwnerId(resultId, ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("Qualification result not found"));
        EntityRecord entity = entityService.getOwned(r.getEntityId(), ownerId);
        return new ResultWithEntity(r, entity);
    }

    @Transactional(readOnly = true)
    public List<QualificationReviewAuditEntity> getAuditTrail(UUID resultId, UUID ownerId) {
        getOwned(resultId, ownerId);
        return auditRepository.findByQualificationResultIdOrderByCreatedAtDesc(resultId);
    }

    @Transactional
    public ResultWithEntity reviewResult(UUID ownerId, UUID resultId, ReviewStatus newStatus, String notes) {
        if (newStatus == null) {
            throw new BadRequestException("reviewStatus must not be null");
        }
        ResultWithEntity existing = getOwned(resultId, ownerId);
        QualificationResultEntity entity = existing.result();
        ReviewStatus prev = entity.getReviewStatus();

        entity.setReviewStatus(newStatus);
        entity.setReviewNotes(notes != null ? notes.trim() : null);
        entity.setReviewedAt(Instant.now());
        QualificationResultEntity saved = resultRepository.save(entity);

        auditRepository.save(new QualificationReviewAuditEntity(
                UUID.randomUUID(),
                saved.getId(),
                ownerId,
                prev,
                newStatus,
                notes != null ? notes.trim() : null
        ));

        return new ResultWithEntity(saved, existing.entity());
    }

    @Transactional(readOnly = true)
    public RunSummary getRunSummary(UUID ownerId, UUID workflowRunId) {
        WorkflowRunEntity wf = workflowService.getOwned(workflowRunId, ownerId);
        int sourcesCount = sourceRepository.findByWorkflowRunIdAndOwnerIdOrderByCreatedAtDesc(workflowRunId, ownerId).size();
        int activeEntitiesCount = entityRepository.findByOwnerIdAndStatus(ownerId, EntityStatus.ACTIVE).size();

        List<QualificationResultEntity> results = resultRepository.findByOwnerIdOrderByTotalScoreDesc(ownerId).stream()
                .filter(r -> workflowRunId.equals(r.getWorkflowRunId()))
                .toList();

        long qualifiedCount = results.stream().filter(r -> r.getQualificationStatus() == QualificationStatus.QUALIFIED).count();
        long excludedCount = results.stream().filter(r -> r.getQualificationStatus() == QualificationStatus.EXCLUDED).count();
        List<String> exclusionReasons = new ArrayList<>();
        int uncertaintyCount = 0;
        for (QualificationResultEntity r : results) {
            exclusionReasons.addAll(readStringList(r.getExclusionReasonsJson()));
            uncertaintyCount += readStringList(r.getUncertaintyNotesJson()).size();
        }

        double aiCost = aiUsageRepository.findTop50ByOwnerIdOrderByCreatedAtDesc(ownerId).stream()
                .filter(u -> workflowRunId.equals(u.getWorkflowRunId()))
                .mapToDouble(AiUsageMetricEntity::getEstimatedCostUsd)
                .sum();

        return new RunSummary(
                wf.getId(),
                wf.getName(),
                wf.getStatus().name(),
                wf.getTasksTotal(),
                wf.getTasksCompleted(),
                wf.getTasksFailed(),
                sourcesCount,
                activeEntitiesCount,
                results.size(),
                qualifiedCount,
                excludedCount,
                exclusionReasons,
                uncertaintyCount,
                aiCost
        );
    }

    @Transactional(readOnly = true)
    public String exportCsv(
            UUID ownerId,
            String outcomeModuleId,
            QualificationStatus qualificationStatus,
            ReviewStatus reviewStatus,
            String search,
            Double minScore,
            String sortBy) {
        List<ResultWithEntity> rows = queryFilteredList(
                ownerId, outcomeModuleId, qualificationStatus, reviewStatus, search, minScore, sortBy);

        StringBuilder sb = new StringBuilder();
        sb.append("resultId,entityId,entityName,primaryDomain,outcomeModuleId,scoreVersion,totalScore,qualificationStatus,reviewStatus,reviewNotes,updatedAt\n");
        for (ResultWithEntity row : rows) {
            QualificationResultEntity r = row.result();
            EntityRecord e = row.entity();
            sb.append(csvCell(r.getId().toString())).append(',')
                    .append(csvCell(e.getId().toString())).append(',')
                    .append(csvCell(e.getCanonicalName())).append(',')
                    .append(csvCell(e.getPrimaryDomain())).append(',')
                    .append(csvCell(r.getOutcomeModuleId())).append(',')
                    .append(csvCell(r.getScoreVersion())).append(',')
                    .append(r.getTotalScore()).append(',')
                    .append(csvCell(r.getQualificationStatus().name())).append(',')
                    .append(csvCell(r.getReviewStatus().name())).append(',')
                    .append(csvCell(r.getReviewNotes())).append(',')
                    .append(csvCell(r.getUpdatedAt().toString()))
                    .append('\n');
        }
        return sb.toString();
    }

    public static String csvCell(String raw) {
        if (raw == null) {
            return "\"\"";
        }
        String safe = raw;
        if (!safe.isEmpty()) {
            char first = safe.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
                safe = "'" + safe;
            }
        }
        return "\"" + safe.replace("\"", "\"\"") + "\"";
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            return "[]";
        }
    }

    private List<String> readStringList(String json) {
        try {
            return objectMapper.readValue(json, STRING_LIST);
        } catch (Exception e) {
            return List.of();
        }
    }

    public record ResultWithEntity(QualificationResultEntity result, EntityRecord entity) {
    }

    public record RunSummary(
            UUID workflowRunId,
            String workflowName,
            String workflowStatus,
            int tasksTotal,
            int tasksCompleted,
            int tasksFailed,
            int sourcesCount,
            int activeEntitiesCount,
            int evaluatedResultsCount,
            long qualifiedCount,
            long excludedCount,
            List<String> exclusionReasons,
            int uncertaintyCount,
            double aiEstimatedCostUsd) {
    }
}
