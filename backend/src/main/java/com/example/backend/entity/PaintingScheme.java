package com.example.backend.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "painting_schemes", schema = "public")
public class PaintingScheme {

    @Id
    @Column(name = "id", nullable = false, updatable = false, columnDefinition = "uuid")
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false, columnDefinition = "uuid")
    private UUID userId;

    @Column(name = "name", nullable = false, columnDefinition = "text")
    private String name;

    @Column(name = "description", columnDefinition = "text")
    private String description;

    @Column(name = "preview_relative_path", columnDefinition = "text")
    private String previewRelativePath;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false, insertable = false, updatable = false)
    private Instant updatedAt;

    protected PaintingScheme() {
    }

    public PaintingScheme(
            UUID userId,
            String name,
            String description,
            String previewRelativePath) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.name = name;
        this.description = description;
        this.previewRelativePath = previewRelativePath;
    }

    public void update(String name, String description, String previewRelativePath) {
        this.name = name;
        this.description = description;
        this.previewRelativePath = previewRelativePath;
    }

    public void updateMetadata(String name, String description) {
        this.name = name;
        this.description = description;
    }

    public void setPreviewRelativePath(String previewRelativePath) {
        this.previewRelativePath = previewRelativePath;
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public String getPreviewRelativePath() {
        return previewRelativePath;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
