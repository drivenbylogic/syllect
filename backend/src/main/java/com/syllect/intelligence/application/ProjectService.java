package com.syllect.intelligence.application;

import com.syllect.intelligence.infrastructure.persistence.ProjectEntity;
import com.syllect.intelligence.infrastructure.persistence.ProjectRepository;
import com.syllect.intelligence.platform.ai.service.PromptEnrichmentService;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Application service for managing user-owned research projects.
 */
@Service
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final PromptEnrichmentService promptEnrichmentService;

    public ProjectService(
            ProjectRepository projectRepository,
            PromptEnrichmentService promptEnrichmentService) {
        this.projectRepository = projectRepository;
        this.promptEnrichmentService = promptEnrichmentService;
    }

    @Transactional
    public ProjectEntity create(UUID ownerId, String name, String description, String objective) {
        String enrichedObjective = promptEnrichmentService
                .enrichObjective(ownerId, null, objective, "commercial-prospecting")
                .enrichedObjective();

        ProjectEntity entity = new ProjectEntity(
                UUID.randomUUID(),
                ownerId,
                name.trim(),
                description != null ? description.trim() : null,
                enrichedObjective,
                ProjectStatus.ACTIVE
        );
        return projectRepository.save(entity);
    }

    @Transactional(readOnly = true)
    public Page<ProjectEntity> listForOwner(UUID ownerId, ProjectStatus status, Pageable pageable) {
        if (status != null) {
            return projectRepository.findByOwnerIdAndStatus(ownerId, status, pageable);
        }
        return projectRepository.findByOwnerId(ownerId, pageable);
    }

    @Transactional(readOnly = true)
    public ProjectEntity getOwned(UUID projectId, UUID ownerId) {
        return projectRepository.findByIdAndOwnerId(projectId, ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));
    }

    @Transactional
    public ProjectEntity update(
            UUID projectId,
            UUID ownerId,
            String name,
            String description,
            String objective,
            ProjectStatus status) {
        ProjectEntity entity = getOwned(projectId, ownerId);
        entity.setName(name.trim());
        entity.setDescription(description != null ? description.trim() : null);
        entity.setObjective(objective.trim());
        if (status != null) {
            entity.setStatus(status);
        }
        return projectRepository.save(entity);
    }

    @Transactional
    public void delete(UUID projectId, UUID ownerId) {
        ProjectEntity entity = getOwned(projectId, ownerId);
        projectRepository.delete(entity);
    }
}
