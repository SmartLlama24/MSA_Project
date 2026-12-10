package com.example.backend.service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import jakarta.persistence.EntityManager;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.example.backend.entity.Paint;
import com.example.backend.entity.PaintingScheme;
import com.example.backend.entity.PaintingSchemeStep;
import com.example.backend.entity.Project;
import com.example.backend.entity.ProjectStep;
import com.example.backend.entity.ProjectPhoto;
import com.example.backend.project.dto.CreateProjectFromSchemeRequest;
import com.example.backend.project.dto.CreateProjectRequest;
import com.example.backend.project.dto.ProjectProgressSummary;
import com.example.backend.project.dto.ProjectResponse;
import com.example.backend.project.dto.ProjectStepRequest;
import com.example.backend.project.dto.ProjectStepResponse;
import com.example.backend.project.dto.ReorderProjectStepsRequest;
import com.example.backend.project.dto.UpdateProjectRequest;
import com.example.backend.repository.PaintRepository;
import com.example.backend.repository.PaintingSchemeRepository;
import com.example.backend.repository.PaintingSchemeStepRepository;
import com.example.backend.repository.ProjectPhotoRepository;
import com.example.backend.repository.ProjectRepository;
import com.example.backend.repository.ProjectStepRepository;
import com.example.backend.storage.ImageStorage;

@Service
public class ProjectService {

    private static final String PROJECT_NOT_FOUND = "Project not found";
    private static final String STEP_NOT_FOUND = "Project step not found";

    private final ProjectRepository projectRepository;
    private final ProjectStepRepository projectStepRepository;
    private final PaintRepository paintRepository;
    private final PaintingSchemeRepository paintingSchemeRepository;
    private final PaintingSchemeStepRepository paintingSchemeStepRepository;
    private final ProjectPhotoRepository projectPhotoRepository;
    private final ImageStorage fileStorageService;
    private final EntityManager entityManager;

    public ProjectService(
            ProjectRepository projectRepository,
            ProjectStepRepository projectStepRepository,
            PaintRepository paintRepository,
            PaintingSchemeRepository paintingSchemeRepository,
            PaintingSchemeStepRepository paintingSchemeStepRepository,
            ProjectPhotoRepository projectPhotoRepository,
            ImageStorage fileStorageService,
            EntityManager entityManager) {
        this.projectRepository = projectRepository;
        this.projectStepRepository = projectStepRepository;
        this.paintRepository = paintRepository;
        this.paintingSchemeRepository = paintingSchemeRepository;
        this.paintingSchemeStepRepository = paintingSchemeStepRepository;
        this.projectPhotoRepository = projectPhotoRepository;
        this.fileStorageService = fileStorageService;
        this.entityManager = entityManager;
    }

    @Transactional(readOnly = true)
    public List<ProjectResponse> getProjects(UUID userId) {
        List<Project> projects = projectRepository.findAllByUserIdOrderByUpdatedAtDesc(userId);
        Map<UUID, ProjectProgressSummary> summariesByProjectId = projectRepository
                .findProgressSummariesByUserId(userId)
                .stream()
                .collect(Collectors.toMap(ProjectProgressSummary::projectId, summary -> summary));
        return projects.stream()
                .map(project -> {
                    ProjectProgressSummary summary = summariesByProjectId.get(project.getId());
                    return ProjectResponse.from(
                            project,
                            Math.toIntExact(summary.completedStepCount()),
                            Math.toIntExact(summary.totalStepCount()),
                            summary.lastStepCompletedAt());
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public ProjectResponse getProject(UUID userId, UUID projectId) {
        return toProjectResponse(requireOwnedProject(userId, projectId));
    }

    @Transactional
    public ProjectResponse createProject(UUID userId, CreateProjectRequest request) {
        Project project = new Project(
                userId,
                request.name().trim(),
                request.subject().trim(),
                request.sourceSchemeId());
        project = projectRepository.saveAndFlush(project);
        entityManager.refresh(project);
        return toProjectResponse(project);
    }

    @Transactional
    public ProjectResponse createProjectFromScheme(
            UUID userId,
            CreateProjectFromSchemeRequest request) {
        PaintingScheme scheme = paintingSchemeRepository.findOwnedByIdForUpdate(request.schemeId(), userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Painting scheme not found"));
        Project project = new Project(
                userId,
                request.name().trim(),
                request.subject().trim(),
                scheme.getId());
        project = projectRepository.saveAndFlush(project);
        entityManager.refresh(project);

        List<PaintingSchemeStep> sourceSteps = paintingSchemeStepRepository
                .findAllWithPaintsBySchemeIdOrderByStepOrder(scheme.getId());
        List<ProjectStep> copiedSteps = new ArrayList<>(sourceSteps.size());
        for (int index = 0; index < sourceSteps.size(); index++) {
            PaintingSchemeStep source = sourceSteps.get(index);
            ProjectStep copy = new ProjectStep(
                    project,
                    index + 1,
                    source.getTitle(),
                    source.getDescription());
            copy.setPaints(new HashSet<>(source.getPaints()));
            copiedSteps.add(copy);
        }
        projectStepRepository.saveAllAndFlush(copiedSteps);
        return toProjectResponse(project);
    }

    @Transactional
    public ProjectResponse updateProject(UUID userId, UUID projectId, UpdateProjectRequest request) {
        Project project = requireOwnedProjectForUpdate(userId, projectId);
        String status = request.status().equals("completed")
                ? "completed"
                : projectStepRepository.countByProject_IdAndIsCompletedTrue(projectId) > 0
                        ? "in_progress"
                        : "planned";
        project.update(
                request.name().trim(),
                request.subject().trim(),
                status,
                request.progress());
        projectRepository.saveAndFlush(project);
        entityManager.refresh(project);
        return toProjectResponse(project);
    }

    @Transactional
    public void deleteProject(UUID userId, UUID projectId) {
        Project project = requireOwnedProjectForUpdate(userId, projectId);
        List<ProjectPhoto> photos = projectPhotoRepository.findAllByProject_IdOrderByCreatedAtAsc(projectId);
        photos.forEach(photo -> fileStorageService.deleteAfterCommit(photo.getRelativePath()));
        project.setCoverPhotoId(null);
        projectRepository.saveAndFlush(project);
        projectPhotoRepository.deleteAll(photos);
        projectPhotoRepository.flush();
        projectRepository.delete(project);
        projectRepository.flush();
    }

    @Transactional(readOnly = true)
    public List<ProjectStepResponse> getProjectSteps(UUID userId, UUID projectId) {
        requireOwnedProject(userId, projectId);
        return projectStepRepository.findAllWithPaintsByProjectIdOrderByStepOrder(projectId).stream()
                .map(ProjectStepResponse::from)
                .toList();
    }

    @Transactional
    public ProjectStepResponse createProjectStep(
            UUID userId,
            UUID projectId,
            ProjectStepRequest request) {
        Project project = requireOwnedProjectForUpdate(userId, projectId);
        List<ProjectStep> existingSteps = projectStepRepository
                .findAllByProject_IdOrderByStepOrderAsc(projectId);
        List<UUID> currentOrder = existingSteps.stream().map(ProjectStep::getId).toList();
        normalizeStepOrder(existingSteps, currentOrder);

        ProjectStep step = new ProjectStep(
                project,
                existingSteps.size() + 1,
                request.title().trim(),
                request.instructions().trim());
        step = projectStepRepository.saveAndFlush(step);
        entityManager.refresh(step);
        return getStepResponse(projectId, step.getId());
    }

    @Transactional
    public ProjectStepResponse updateProjectStep(
            UUID userId,
            UUID projectId,
            UUID stepId,
            ProjectStepRequest request) {
        requireOwnedProjectForUpdate(userId, projectId);
        ProjectStep step = requireProjectStep(projectId, stepId);
        step.update(request.title().trim(), request.instructions().trim());
        projectStepRepository.saveAndFlush(step);
        entityManager.refresh(step);
        return getStepResponse(projectId, stepId);
    }

    @Transactional
    public ProjectStepResponse setStepCompletion(
            UUID userId,
            UUID projectId,
            UUID stepId,
            boolean completed) {
        requireOwnedProjectForUpdate(userId, projectId);
        ProjectStep step = requireProjectStep(projectId, stepId);
        step.setCompleted(completed);
        projectStepRepository.saveAndFlush(step);
        entityManager.refresh(step);
        return getStepResponse(projectId, stepId);
    }

    @Transactional
    public ProjectStepResponse setStepPaints(
            UUID userId,
            UUID projectId,
            UUID stepId,
            List<UUID> paintIds) {
        requireOwnedProjectForUpdate(userId, projectId);
        ProjectStep step = requireProjectStep(projectId, stepId);
        if (new HashSet<>(paintIds).size() != paintIds.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Duplicate paint IDs are not allowed");
        }
        List<Paint> paints = paintRepository.findAllById(paintIds);
        if (paints.size() != paintIds.size()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Paint not found");
        }
        step.setPaints(new HashSet<>(paints));
        projectStepRepository.saveAndFlush(step);
        entityManager.refresh(step);
        return getStepResponse(projectId, stepId);
    }

    @Transactional
    public List<ProjectStepResponse> reorderProjectSteps(
            UUID userId,
            UUID projectId,
            ReorderProjectStepsRequest request) {
        requireOwnedProjectForUpdate(userId, projectId);
        List<ProjectStep> steps = projectStepRepository.findAllByProject_IdOrderByStepOrderAsc(projectId);
        List<UUID> orderedIds = request.orderedStepIds();
        Set<UUID> existingIds = new HashSet<>();
        for (ProjectStep step : steps) {
            existingIds.add(step.getId());
        }
        if (orderedIds.size() != steps.size()
                || new HashSet<>(orderedIds).size() != orderedIds.size()
                || !existingIds.equals(new HashSet<>(orderedIds))) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "The reordered step IDs must include every project step exactly once");
        }
        normalizeStepOrder(steps, orderedIds);
        return projectStepRepository.findAllWithPaintsByProjectIdOrderByStepOrder(projectId).stream()
                .map(ProjectStepResponse::from)
                .toList();
    }

    @Transactional
    public void deleteProjectStep(UUID userId, UUID projectId, UUID stepId) {
        requireOwnedProjectForUpdate(userId, projectId);
        ProjectStep step = requireProjectStep(projectId, stepId);
        List<ProjectPhoto> progressPhotos = projectPhotoRepository
                .findAllByProject_IdAndProjectStepIdOrderByCreatedAtAsc(projectId, stepId);
        progressPhotos.forEach(photo -> fileStorageService.deleteAfterCommit(photo.getRelativePath()));
        projectPhotoRepository.deleteAll(progressPhotos);
        projectPhotoRepository.flush();
        projectStepRepository.delete(step);
        projectStepRepository.flush();

        List<ProjectStep> remainingSteps = projectStepRepository
                .findAllByProject_IdOrderByStepOrderAsc(projectId);
        List<UUID> remainingOrder = remainingSteps.stream().map(ProjectStep::getId).toList();
        normalizeStepOrder(remainingSteps, remainingOrder);
    }

    private ProjectResponse toProjectResponse(Project project) {
        UUID projectId = project.getId();
        int total = Math.toIntExact(projectStepRepository.countByProject_Id(projectId));
        int completed = Math.toIntExact(projectStepRepository.countByProject_IdAndIsCompletedTrue(projectId));
        Instant lastStepCompletedAt = projectStepRepository.findLatestCompletedAt(projectId);
        return ProjectResponse.from(project, completed, total, lastStepCompletedAt);
    }

    private Project requireOwnedProject(UUID userId, UUID projectId) {
        return projectRepository.findByIdAndUserId(projectId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, PROJECT_NOT_FOUND));
    }

    private Project requireOwnedProjectForUpdate(UUID userId, UUID projectId) {
        return projectRepository.findOwnedByIdForUpdate(projectId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, PROJECT_NOT_FOUND));
    }

    private ProjectStep requireProjectStep(UUID projectId, UUID stepId) {
        return projectStepRepository.findByIdAndProject_Id(stepId, projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, STEP_NOT_FOUND));
    }

    private ProjectStepResponse getStepResponse(UUID projectId, UUID stepId) {
        return projectStepRepository.findWithPaintsByIdAndProjectId(stepId, projectId)
                .map(ProjectStepResponse::from)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, STEP_NOT_FOUND));
    }

    private void normalizeStepOrder(List<ProjectStep> steps, List<UUID> desiredOrder) {
        if (steps.isEmpty()) {
            return;
        }

        Map<UUID, ProjectStep> stepsById = new HashMap<>();
        int maxOrder = 0;
        for (ProjectStep step : steps) {
            stepsById.put(step.getId(), step);
            maxOrder = Math.max(maxOrder, step.getStepOrder());
        }
        List<ProjectStep> orderedSteps = new ArrayList<>(desiredOrder.size());
        for (UUID stepId : desiredOrder) {
            ProjectStep step = stepsById.get(stepId);
            if (step == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Step does not belong to this project");
            }
            orderedSteps.add(step);
        }

        int temporaryStart = maxOrder + orderedSteps.size() + 1;
        for (int index = 0; index < orderedSteps.size(); index++) {
            orderedSteps.get(index).setStepOrder(temporaryStart + index);
        }
        projectStepRepository.saveAllAndFlush(orderedSteps);

        for (int index = 0; index < orderedSteps.size(); index++) {
            orderedSteps.get(index).setStepOrder(index + 1);
        }
        projectStepRepository.saveAllAndFlush(orderedSteps);
        for (ProjectStep step : orderedSteps) {
            entityManager.refresh(step);
        }
    }
}
