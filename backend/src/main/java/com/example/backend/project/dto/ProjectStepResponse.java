package com.example.backend.project.dto;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import com.example.backend.catalog.dto.PaintResponse;
import com.example.backend.entity.ProjectStep;

public record ProjectStepResponse(
        UUID id,
        UUID projectId,
        int stepOrder,
        String title,
        String instructions,
        boolean isCompleted,
        Instant createdAt,
        Instant updatedAt,
        List<PaintResponse> paints) {

    public static ProjectStepResponse from(ProjectStep step) {
        List<PaintResponse> paints = step.getPaints().stream()
                .sorted(Comparator.comparing(paint -> paint.getName().toLowerCase()))
                .map(PaintResponse::from)
                .toList();
        return new ProjectStepResponse(
                step.getId(),
                step.getProject().getId(),
                step.getStepOrder(),
                step.getTitle(),
                step.getInstructions(),
                step.isCompleted(),
                step.getCreatedAt(),
                step.getUpdatedAt(),
                paints);
    }
}
