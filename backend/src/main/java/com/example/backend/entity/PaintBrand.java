package com.example.backend.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "paint_brands", schema = "public")
public class PaintBrand {

    @Id
    @Column(name = "id", nullable = false, updatable = false, columnDefinition = "uuid")
    private UUID id;

    @Column(name = "name", nullable = false, unique = true, columnDefinition = "text")
    private String name;

    @Column(name = "logo_path", columnDefinition = "text")
    private String logoPath;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected PaintBrand() {
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getLogoPath() {
        return logoPath;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
