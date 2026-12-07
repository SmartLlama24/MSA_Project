package com.example.backend.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.backend.entity.PaintingSchemeStep;

public interface PaintingSchemeStepRepository extends JpaRepository<PaintingSchemeStep, UUID> {

    List<PaintingSchemeStep> findAllByScheme_IdOrderByStepOrderAsc(UUID schemeId);

    @Query("""
            select distinct step
            from PaintingSchemeStep step
            left join fetch step.paints
            where step.scheme.id = :schemeId
            order by step.stepOrder
            """)
    List<PaintingSchemeStep> findAllWithPaintsBySchemeIdOrderByStepOrder(
            @Param("schemeId") UUID schemeId);

    @Query("""
            select distinct step
            from PaintingSchemeStep step
            left join fetch step.paints
            where step.scheme.id in :schemeIds
            order by step.scheme.id, step.stepOrder
            """)
    List<PaintingSchemeStep> findAllWithPaintsBySchemeIds(
            @Param("schemeIds") Collection<UUID> schemeIds);

    @Query("""
            select distinct step
            from PaintingSchemeStep step
            left join fetch step.paints
            where step.id = :stepId and step.scheme.id = :schemeId
            """)
    Optional<PaintingSchemeStep> findWithPaintsByIdAndSchemeId(
            @Param("stepId") UUID stepId,
            @Param("schemeId") UUID schemeId);

    Optional<PaintingSchemeStep> findByIdAndScheme_Id(UUID stepId, UUID schemeId);
}
