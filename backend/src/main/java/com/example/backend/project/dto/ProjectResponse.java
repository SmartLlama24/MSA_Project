package com.example.backend.project.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import com.example.backend.entity.Project;

public record ProjectResponse(
        UUID id,
        String name,
        String subject,
        String status,
        BigDecimal progress,
        Instant createdAt,
        Instant updatedAt,
        Instant lastStepCompletedAt,
        UUID coverPhotoId,
        UUID sourceSchemeId,
        int completedStepCount,
        int totalStepCount) {

    public static ProjectResponse from(
            Project project,
            int completedStepCount,
            int totalStepCount,
            Instant lastStepCompletedAt) {
        return new ProjectResponse(
                project.getId(),
                project.getName(),
                project.getSubject(),
                project.getStatus(),
                project.getProgress(),
                project.getCreatedAt(),
                project.getUpdatedAt(),
                lastStepCompletedAt,
                project.getCoverPhotoId(),
                project.getSourceSchemeId(),
                completedStepCount,
                totalStepCount);
    }
}
