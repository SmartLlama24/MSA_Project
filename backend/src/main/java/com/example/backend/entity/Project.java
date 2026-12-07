package com.example.backend.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "projects", schema = "public")
public class Project {

    @Id
    @Column(name = "id", nullable = false, updatable = false, columnDefinition = "uuid")
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false, columnDefinition = "uuid")
    private UUID userId;

    @Column(name = "name", nullable = false, columnDefinition = "text")
    private String name;

    @Column(name = "subject", nullable = false, columnDefinition = "text")
    private String subject;

    @Column(name = "status", nullable = false, columnDefinition = "text")
    private String status;

    @Column(name = "progress", nullable = false)
    private BigDecimal progress;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false, insertable = false, updatable = false)
    private Instant updatedAt;

    @Column(name = "cover_photo_id", columnDefinition = "uuid")
    private UUID coverPhotoId;

    @Column(name = "source_scheme_id", columnDefinition = "uuid")
    private UUID sourceSchemeId;

    protected Project() {
    }

    public Project(UUID userId, String name, String subject, UUID sourceSchemeId) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.name = name;
        this.subject = subject;
        this.status = "planned";
        this.progress = BigDecimal.ZERO;
        this.sourceSchemeId = sourceSchemeId;
    }

    public void update(String name, String subject, String status, BigDecimal progress) {
        this.name = name;
        this.subject = subject;
        this.status = status;
        this.progress = progress;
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

    public String getSubject() {
        return subject;
    }

    public String getStatus() {
        return status;
    }

    public BigDecimal getProgress() {
        return progress;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public UUID getCoverPhotoId() {
        return coverPhotoId;
    }

    public void setCoverPhotoId(UUID coverPhotoId) {
        this.coverPhotoId = coverPhotoId;
    }

    public UUID getSourceSchemeId() {
        return sourceSchemeId;
    }
}
