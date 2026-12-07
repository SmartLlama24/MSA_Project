package com.example.backend.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.backend.entity.ProjectStep;

public interface ProjectStepRepository extends JpaRepository<ProjectStep, UUID> {

    List<ProjectStep> findAllByProject_IdOrderByStepOrderAsc(UUID projectId);

    @Query("""
            select distinct step
            from ProjectStep step
            left join fetch step.paints
            where step.project.id = :projectId
            order by step.stepOrder
            """)
    List<ProjectStep> findAllWithPaintsByProjectIdOrderByStepOrder(
            @Param("projectId") UUID projectId);

    @Query("""
            select distinct step
            from ProjectStep step
            left join fetch step.paints
            where step.id = :stepId and step.project.id = :projectId
            """)
    Optional<ProjectStep> findWithPaintsByIdAndProjectId(
            @Param("stepId") UUID stepId,
            @Param("projectId") UUID projectId);

    Optional<ProjectStep> findByIdAndProject_Id(UUID stepId, UUID projectId);

    long countByProject_Id(UUID projectId);

    long countByProject_IdAndIsCompletedTrue(UUID projectId);

    @Query("""
            select max(step.updatedAt)
            from ProjectStep step
            where step.project.id = :projectId and step.isCompleted = true
            """)
    java.time.Instant findLatestCompletedAt(@Param("projectId") UUID projectId);
}
