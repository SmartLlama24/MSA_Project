package com.example.backend.scheme.dto;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import com.example.backend.catalog.dto.PaintResponse;
import com.example.backend.entity.PaintingSchemeStep;

public record PaintingSchemeStepResponse(
        UUID id,
        UUID schemeId,
        int stepOrder,
        String title,
        String description,
        Instant createdAt,
        Instant updatedAt,
        List<PaintResponse> paints) {

    public static PaintingSchemeStepResponse from(PaintingSchemeStep step) {
        List<PaintResponse> paints = step.getPaints().stream()
                .sorted(Comparator.comparing(paint -> paint.getName().toLowerCase()))
                .map(PaintResponse::from)
                .toList();
        return new PaintingSchemeStepResponse(
                step.getId(),
                step.getScheme().getId(),
                step.getStepOrder(),
                step.getTitle(),
                step.getDescription(),
                step.getCreatedAt(),
                step.getUpdatedAt(),
                paints);
    }
}
