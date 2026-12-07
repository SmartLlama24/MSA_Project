package com.example.backend.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.backend.entity.Project;
import com.example.backend.project.dto.ProjectProgressSummary;

public interface ProjectRepository extends JpaRepository<Project, UUID> {

    List<Project> findAllByUserIdOrderByUpdatedAtDesc(UUID userId);

    @Query("""
            select new com.example.backend.project.dto.ProjectProgressSummary(
                project.id,
                count(step.id),
                sum(case when step.isCompleted = true then 1 else 0 end),
                max(case when step.isCompleted = true then step.updatedAt else null end))
            from Project project
            left join ProjectStep step on step.project.id = project.id
            where project.userId = :userId
            group by project.id
            """)
    List<ProjectProgressSummary> findProgressSummariesByUserId(@Param("userId") UUID userId);

    Optional<Project> findByIdAndUserId(UUID projectId, UUID userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select project from Project project where project.id = :projectId and project.userId = :userId")
    Optional<Project> findOwnedByIdForUpdate(
            @Param("projectId") UUID projectId,
            @Param("userId") UUID userId);
}
