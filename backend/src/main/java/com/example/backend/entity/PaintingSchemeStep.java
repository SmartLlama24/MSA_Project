package com.example.backend.entity;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "painting_scheme_steps", schema = "public")
public class PaintingSchemeStep {

    @Id
    @Column(name = "id", nullable = false, updatable = false, columnDefinition = "uuid")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "scheme_id", nullable = false)
    private PaintingScheme scheme;

    @Column(name = "step_order", nullable = false)
    private int stepOrder;

    @Column(name = "title", nullable = false, columnDefinition = "text")
    private String title;

    @Column(name = "description", nullable = false, columnDefinition = "text")
    private String description;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false, insertable = false, updatable = false)
    private Instant updatedAt;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "painting_scheme_step_paints",
            schema = "public",
            joinColumns = @JoinColumn(name = "step_id"),
            inverseJoinColumns = @JoinColumn(name = "paint_id"))
    private Set<Paint> paints = new HashSet<>();

    protected PaintingSchemeStep() {
    }

    public PaintingSchemeStep(
            PaintingScheme scheme,
            int stepOrder,
            String title,
            String description) {
        this.id = UUID.randomUUID();
        this.scheme = scheme;
        this.stepOrder = stepOrder;
        this.title = title;
        this.description = description;
    }

    public void update(String title, String description) {
        this.title = title;
        this.description = description;
    }

    public void setStepOrder(int stepOrder) {
        this.stepOrder = stepOrder;
    }

    public void setPaints(Set<Paint> paints) {
        this.paints = new HashSet<>(paints);
    }

    public UUID getId() {
        return id;
    }

    public PaintingScheme getScheme() {
        return scheme;
    }

    public int getStepOrder() {
        return stepOrder;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Set<Paint> getPaints() {
        return paints;
    }
}
