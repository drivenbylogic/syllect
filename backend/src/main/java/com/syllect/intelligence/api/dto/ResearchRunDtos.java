package com.syllect.intelligence.api.dto;

import com.syllect.intelligence.application.OutcomeProfile;
import com.syllect.intelligence.application.ResearchRunStatus;
import com.syllect.intelligence.infrastructure.persistence.ResearchRunEntity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public final class ResearchRunDtos {

    private ResearchRunDtos() {
    }

    public record CreateRunRequest(
            @Size(max = 4000) String objective,
            @NotBlank @Size(max = 64) String outcomeProfile) {
    }

    public record ResearchRunResponse(
            UUID id,
            UUID projectId,
            String objective,
            String outcomeProfile,
            ResearchRunStatus status,
            Instant createdAt,
            Instant updatedAt) {

        public static ResearchRunResponse from(ResearchRunEntity entity) {
            return new ResearchRunResponse(
                    entity.getId(),
                    entity.getProjectId(),
                    entity.getObjective(),
                    entity.getOutcomeProfile(),
                    entity.getStatus(),
                    entity.getCreatedAt(),
                    entity.getUpdatedAt()
            );
        }
    }

    public record ExecuteRunResponse(
            ResearchRunResponse run,
            UUID workflowRunId) {
    }

    public record OutcomeProfileResponse(
            String id,
            String displayName,
            String description) {

        public static OutcomeProfileResponse from(OutcomeProfile profile) {
            return new OutcomeProfileResponse(profile.getId(), profile.getDisplayName(), profile.getDescription());
        }
    }
}
