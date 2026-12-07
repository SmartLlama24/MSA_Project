package com.example.backend.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "user_paints", schema = "public")
@IdClass(UserPaintId.class)
public class UserPaint {

    @Id
    @Column(name = "user_id", nullable = false, columnDefinition = "uuid")
    private UUID userId;

    @Id
    @Column(name = "paint_id", nullable = false, columnDefinition = "uuid")
    private UUID paintId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "paint_id", insertable = false, updatable = false, nullable = false)
    private Paint paint;

    @Column(name = "status", nullable = false, columnDefinition = "text")
    private String status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected UserPaint() {
    }

    public UserPaint(UUID userId, Paint paint, String status, Instant now) {
        this.userId = userId;
        this.paintId = paint.getId();
        this.paint = paint;
        this.status = status;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void updateStatus(String status, Instant updatedAt) {
        this.status = status;
        this.updatedAt = updatedAt;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getPaintId() {
        return paintId;
    }

    public Paint getPaint() {
        return paint;
    }

    public String getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
