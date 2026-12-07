package com.example.backend.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "project_photos", schema = "public")
public class ProjectPhoto {

    @Id
    @Column(name = "id", nullable = false, updatable = false, columnDefinition = "uuid")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @Column(name = "project_step_id", columnDefinition = "uuid")
    private UUID projectStepId;

    @Column(name = "relative_path", nullable = false, unique = true, columnDefinition = "text")
    private String relativePath;

    @Column(name = "image_type", nullable = false, columnDefinition = "text")
    private String imageType;

    @Column(name = "original_filename", nullable = false, columnDefinition = "text")
    private String originalFilename;

    @Column(name = "content_type", nullable = false, columnDefinition = "text")
    private String contentType;

    @Column(name = "file_size", nullable = false)
    private long fileSize;

    @Column(name = "caption", columnDefinition = "text")
    private String caption;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    protected ProjectPhoto() {
    }

    public ProjectPhoto(
            Project project,
            UUID projectStepId,
            String relativePath,
            String imageType,
            String originalFilename,
            String contentType,
            long fileSize) {
        this.id = UUID.randomUUID();
        this.project = project;
        this.projectStepId = projectStepId;
        this.relativePath = relativePath;
        this.imageType = imageType;
        this.originalFilename = originalFilename;
        this.contentType = contentType;
        this.fileSize = fileSize;
    }

    public void relocate(String relativePath, String imageType) {
        this.relativePath = relativePath;
        this.imageType = imageType;
    }

    public UUID getId() {
        return id;
    }

    public Project getProject() {
        return project;
    }

    public UUID getProjectStepId() {
        return projectStepId;
    }

    public String getRelativePath() {
        return relativePath;
    }

    public String getImageType() {
        return imageType;
    }

    public String getOriginalFilename() {
        return originalFilename;
    }

    public String getContentType() {
        return contentType;
    }

    public long getFileSize() {
        return fileSize;
    }

    public String getCaption() {
        return caption;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
