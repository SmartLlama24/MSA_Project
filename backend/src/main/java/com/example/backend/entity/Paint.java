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
@Table(name = "paints", schema = "public")
public class Paint {

    @Id
    @Column(name = "id", nullable = false, updatable = false, columnDefinition = "uuid")
    private UUID id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "brand_id", nullable = false)
    private PaintBrand brand;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "range_id")
    private PaintRange paintRange;

    @Column(name = "name", nullable = false, columnDefinition = "text")
    private String name;

    @Column(name = "paint_type", nullable = false, columnDefinition = "text")
    private String paintType;

    @Column(name = "hex_color", columnDefinition = "text")
    private String hexColor;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Paint() {
    }

    public UUID getId() {
        return id;
    }

    public PaintBrand getBrand() {
        return brand;
    }

    public PaintRange getPaintRange() {
        return paintRange;
    }

    public String getName() {
        return name;
    }

    public String getPaintType() {
        return paintType;
    }

    public String getHexColor() {
        return hexColor;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
