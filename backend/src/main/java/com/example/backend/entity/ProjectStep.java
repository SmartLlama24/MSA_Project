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
@Table(name = "project_steps", schema = "public")
public class ProjectStep {

    @Id
    @Column(name = "id", nullable = false, updatable = false, columnDefinition = "uuid")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @Column(name = "step_order", nullable = false)
    private int stepOrder;

    @Column(name = "title", nullable = false, columnDefinition = "text")
    private String title;

    @Column(name = "instructions", nullable = false, columnDefinition = "text")
    private String instructions;

    @Column(name = "is_completed", nullable = false)
    private boolean isCompleted;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false, insertable = false, updatable = false)
    private Instant updatedAt;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "step_paints",
            schema = "public",
            joinColumns = @JoinColumn(name = "step_id"),
            inverseJoinColumns = @JoinColumn(name = "paint_id"))
    private Set<Paint> paints = new HashSet<>();

    protected ProjectStep() {
    }

    public ProjectStep(Project project, int stepOrder, String title, String instructions) {
        this.id = UUID.randomUUID();
        this.project = project;
        this.stepOrder = stepOrder;
        this.title = title;
        this.instructions = instructions;
    }

    public void update(String title, String instructions) {
        this.title = title;
        this.instructions = instructions;
    }

    public void setCompleted(boolean completed) {
        this.isCompleted = completed;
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

    public Project getProject() {
        return project;
    }

    public int getStepOrder() {
        return stepOrder;
    }

    public String getTitle() {
        return title;
    }

    public String getInstructions() {
        return instructions;
    }

    public boolean isCompleted() {
        return isCompleted;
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
