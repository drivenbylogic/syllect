package com.syllect.intelligence.api.dto;

import com.syllect.intelligence.application.ProjectStatus;
import com.syllect.intelligence.infrastructure.persistence.ProjectEntity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public final class ProjectDtos {

    private ProjectDtos() {
    }

    public record CreateProjectRequest(
            @NotBlank @Size(min = 2, max = 160) String name,
            @Size(max = 2000) String description,
            @NotBlank @Size(min = 4, max = 4000) String objective) {
    }

    public record UpdateProjectRequest(
            @NotBlank @Size(min = 2, max = 160) String name,
            @Size(max = 2000) String description,
            @NotBlank @Size(min = 4, max = 4000) String objective,
            ProjectStatus status) {
    }

    public record ProjectResponse(
            UUID id,
            String name,
            String description,
            String objective,
            ProjectStatus status,
            Instant createdAt,
            Instant updatedAt) {

        public static ProjectResponse from(ProjectEntity entity) {
            return new ProjectResponse(
                    entity.getId(),
                    entity.getName(),
                    entity.getDescription(),
                    entity.getObjective(),
                    entity.getStatus(),
                    entity.getCreatedAt(),
                    entity.getUpdatedAt()
            );
        }
    }
}
