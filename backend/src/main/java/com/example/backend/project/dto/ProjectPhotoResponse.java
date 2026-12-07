package com.example.backend.project.dto;

import java.time.Instant;
import java.util.UUID;

import com.example.backend.entity.ProjectPhoto;

public record ProjectPhotoResponse(
        UUID id,
        UUID projectId,
        UUID projectStepId,
        String imageType,
        String originalFilename,
        String contentType,
        long fileSize,
        String caption,
        Instant createdAt,
        String imageUrl) {

    public static ProjectPhotoResponse from(ProjectPhoto photo) {
        return new ProjectPhotoResponse(
                photo.getId(),
                photo.getProject().getId(),
                photo.getProjectStepId(),
                photo.getImageType(),
                photo.getOriginalFilename(),
                photo.getContentType(),
                photo.getFileSize(),
                photo.getCaption(),
                photo.getCreatedAt(),
                "/api/projects/" + photo.getProject().getId()
                        + "/photos/" + photo.getId() + "/content");
    }
}
