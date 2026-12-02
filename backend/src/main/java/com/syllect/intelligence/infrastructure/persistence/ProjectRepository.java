package com.syllect.intelligence.infrastructure.persistence;

import com.syllect.intelligence.application.ProjectStatus;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectRepository extends JpaRepository<ProjectEntity, UUID> {
    Page<ProjectEntity> findByOwnerId(UUID ownerId, Pageable pageable);

    Page<ProjectEntity> findByOwnerIdAndStatus(UUID ownerId, ProjectStatus status, Pageable pageable);

    Optional<ProjectEntity> findByIdAndOwnerId(UUID id, UUID ownerId);
}
