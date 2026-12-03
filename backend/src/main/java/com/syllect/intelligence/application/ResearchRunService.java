package com.syllect.intelligence.application;

import com.syllect.intelligence.infrastructure.persistence.ProjectEntity;
import com.syllect.intelligence.infrastructure.persistence.ResearchRunEntity;
import com.syllect.intelligence.infrastructure.persistence.ResearchRunRepository;
import com.syllect.intelligence.platform.ai.service.PromptEnrichmentService;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Application service for creating and listing Phase 1 research run records.
 */
@Service
public class ResearchRunService {

    private final ResearchRunRepository researchRunRepository;
    private final ProjectService projectService;
    private final PromptEnrichmentService promptEnrichmentService;

    public ResearchRunService(
            ResearchRunRepository researchRunRepository,
            ProjectService projectService,
            PromptEnrichmentService promptEnrichmentService) {
        this.researchRunRepository = researchRunRepository;
        this.projectService = projectService;
        this.promptEnrichmentService = promptEnrichmentService;
    }

    @Transactional
    public ResearchRunEntity create(UUID projectId, UUID ownerId, String objective, String outcomeProfileId) {
        ProjectEntity project = projectService.getOwned(projectId, ownerId);
        OutcomeProfile profile = OutcomeProfile.fromId(outcomeProfileId)
                .orElseThrow(() -> new BadRequestException("Unsupported outcome profile: " + outcomeProfileId));

        String effectiveObjective = (objective == null || objective.isBlank())
                ? project.getObjective()
                : promptEnrichmentService.enrichObjective(ownerId, null, objective, profile.getId())
                        .enrichedObjective();

        ResearchRunEntity entity = new ResearchRunEntity(
                UUID.randomUUID(),
                project.getId(),
                ownerId,
                effectiveObjective,
                profile.getId(),
                ResearchRunStatus.PLANNED
        );
        return researchRunRepository.save(entity);
    }

    @Transactional(readOnly = true)
    public Page<ResearchRunEntity> listByProject(UUID projectId, UUID ownerId, Pageable pageable) {
        projectService.getOwned(projectId, ownerId);
        return researchRunRepository.findByProjectIdAndOwnerId(projectId, ownerId, pageable);
    }

    @Transactional(readOnly = true)
    public Page<ResearchRunEntity> listForOwner(UUID ownerId, Pageable pageable) {
        return researchRunRepository.findByOwnerId(ownerId, pageable);
    }

    @Transactional(readOnly = true)
    public ResearchRunEntity getOwned(UUID runId, UUID ownerId) {
        return researchRunRepository.findByIdAndOwnerId(runId, ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("Research run not found"));
    }
}
