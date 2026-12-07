package com.example.backend.scheme.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.example.backend.entity.PaintingScheme;

public record PaintingSchemeResponse(
        UUID id,
        String name,
        String description,
        String previewUrl,
        Instant createdAt,
        Instant updatedAt,
        int stepCount,
        List<PaintingSchemeStepResponse> steps) {

    public static PaintingSchemeResponse from(
            PaintingScheme scheme,
            List<PaintingSchemeStepResponse> steps) {
        return new PaintingSchemeResponse(
                scheme.getId(),
                scheme.getName(),
                scheme.getDescription(),
                scheme.getPreviewRelativePath() == null
                        ? null
                        : "/api/painting-schemes/" + scheme.getId() + "/preview",
                scheme.getCreatedAt(),
                scheme.getUpdatedAt(),
                steps.size(),
                steps);
    }
}
