package com.example.backend.service;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.EntityManager;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.example.backend.entity.Project;
import com.example.backend.entity.ProjectPhoto;
import com.example.backend.entity.ProjectStep;
import com.example.backend.project.dto.ProjectPhotoResponse;
import com.example.backend.repository.ProjectPhotoRepository;
import com.example.backend.repository.ProjectRepository;
import com.example.backend.repository.ProjectStepRepository;
import com.example.backend.storage.ImageStorage;
import com.example.backend.storage.StoredFile;
import com.example.backend.storage.StoredImage;

@Service
public class ProjectPhotoService {

    private static final String PROJECT_NOT_FOUND = "Project not found";
    private static final String PHOTO_NOT_FOUND = "Project photo not found";

    private final ProjectRepository projectRepository;
    private final ProjectStepRepository projectStepRepository;
    private final ProjectPhotoRepository projectPhotoRepository;
    private final ImageStorage fileStorageService;
    private final EntityManager entityManager;

    public ProjectPhotoService(
            ProjectRepository projectRepository,
            ProjectStepRepository projectStepRepository,
            ProjectPhotoRepository projectPhotoRepository,
            ImageStorage fileStorageService,
            EntityManager entityManager) {
        this.projectRepository = projectRepository;
        this.projectStepRepository = projectStepRepository;
        this.projectPhotoRepository = projectPhotoRepository;
        this.fileStorageService = fileStorageService;
        this.entityManager = entityManager;
    }

    @Transactional(readOnly = true)
    public List<ProjectPhotoResponse> getPhotos(UUID userId, UUID projectId, UUID stepId) {
        requireOwnedProject(userId, projectId);
        if (stepId != null) {
            requireProjectStep(projectId, stepId);
            return projectPhotoRepository
                    .findAllByProject_IdAndProjectStepIdOrderByCreatedAtAsc(projectId, stepId)
                    .stream()
                    .map(ProjectPhotoResponse::from)
                    .toList();
        }
        return projectPhotoRepository.findAllByProject_IdOrderByCreatedAtAsc(projectId)
                .stream()
                .map(ProjectPhotoResponse::from)
                .toList();
    }

    @Transactional
    public ProjectPhotoResponse uploadPhoto(
            UUID userId,
            UUID projectId,
            UUID stepId,
            MultipartFile file) {
        Project project = requireOwnedProjectForUpdate(userId, projectId);
        if (stepId != null) {
            requireProjectStep(projectId, stepId);
        }
        String imageType = stepId == null ? "reference" : "progress";
        ProjectPhoto photo = storePhoto(project, stepId, imageType, file);
        photo = projectPhotoRepository.saveAndFlush(photo);
        entityManager.refresh(photo);
        return ProjectPhotoResponse.from(photo);
    }

    @Transactional
    public ProjectPhotoResponse uploadCover(UUID userId, UUID projectId, MultipartFile file) {
        Project project = requireOwnedProjectForUpdate(userId, projectId);
        moveExistingCoverToReference(project);

        ProjectPhoto photo = storePhoto(project, null, "cover", file);
        photo = projectPhotoRepository.saveAndFlush(photo);
        project.setCoverPhotoId(photo.getId());
        projectRepository.saveAndFlush(project);
        entityManager.refresh(photo);
        return ProjectPhotoResponse.from(photo);
    }

    @Transactional(readOnly = true)
    public StoredFile getPhotoContent(UUID userId, UUID projectId, UUID photoId) {
        requireOwnedProject(userId, projectId);
        ProjectPhoto photo = requirePhoto(projectId, photoId);
        return fileStorageService.load(photo.getRelativePath(), photo.getContentType());
    }

    @Transactional(readOnly = true)
    public StoredFile getCoverContent(UUID userId, UUID projectId) {
        Project project = requireOwnedProject(userId, projectId);
        if (project.getCoverPhotoId() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Project cover not found");
        }
        ProjectPhoto photo = requirePhoto(projectId, project.getCoverPhotoId());
        return fileStorageService.load(photo.getRelativePath(), photo.getContentType());
    }

    @Transactional
    public void deletePhoto(UUID userId, UUID projectId, UUID photoId) {
        Project project = requireOwnedProjectForUpdate(userId, projectId);
        ProjectPhoto photo = requirePhoto(projectId, photoId);
        if (photoId.equals(project.getCoverPhotoId())) {
            project.setCoverPhotoId(null);
            projectRepository.saveAndFlush(project);
        }
        fileStorageService.deleteAfterCommit(photo.getRelativePath());
        projectPhotoRepository.delete(photo);
        projectPhotoRepository.flush();
    }

    @Transactional
    public void setCover(UUID userId, UUID projectId, UUID photoId) {
        Project project = requireOwnedProjectForUpdate(userId, projectId);
        if (photoId == null) {
            ProjectPhoto oldCover = getCurrentCover(project);
            if (oldCover != null) {
                movePhoto(oldCover, "reference");
            }
            project.setCoverPhotoId(null);
            projectRepository.saveAndFlush(project);
            return;
        }

        ProjectPhoto requestedCover = requirePhoto(projectId, photoId);
        if (requestedCover.getProjectStepId() != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A progress photo cannot be a project cover");
        }
        if (photoId.equals(project.getCoverPhotoId())) {
            return;
        }

        moveExistingCoverToReference(project);
        movePhoto(requestedCover, "cover");
        project.setCoverPhotoId(photoId);
        projectRepository.saveAndFlush(project);
    }

    @Transactional
    public void deleteCover(UUID userId, UUID projectId) {
        Project project = requireOwnedProjectForUpdate(userId, projectId);
        ProjectPhoto cover = getCurrentCover(project);
        if (cover == null) {
            return;
        }
        project.setCoverPhotoId(null);
        projectRepository.saveAndFlush(project);
        fileStorageService.deleteAfterCommit(cover.getRelativePath());
        projectPhotoRepository.delete(cover);
        projectPhotoRepository.flush();
    }

    private ProjectPhoto storePhoto(
            Project project,
            UUID stepId,
            String imageType,
            MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "An image file is required");
        }
        try {
            StoredImage storedImage = fileStorageService.storeProjectImage(
                    project.getUserId(),
                    project.getId(),
                    stepId,
                    imageType,
                    file.getBytes(),
                    file.getOriginalFilename());
            return new ProjectPhoto(
                    project,
                    stepId,
                    storedImage.relativePath(),
                    imageType,
                    storedImage.originalFilename(),
                    storedImage.contentType(),
                    storedImage.fileSize());
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Could not read the uploaded image", exception);
        }
    }

    private void moveExistingCoverToReference(Project project) {
        ProjectPhoto oldCover = getCurrentCover(project);
        if (oldCover != null) {
            movePhoto(oldCover, "reference");
        }
    }

    private void movePhoto(ProjectPhoto photo, String imageType) {
        if (photo.getImageType().equals(imageType)) {
            return;
        }
        String filename = java.nio.file.Path.of(photo.getRelativePath()).getFileName().toString();
        String newPath = java.nio.file.Path.of(
                "users",
                photo.getProject().getUserId().toString(),
                "projects",
                photo.getProject().getId().toString(),
                imageType,
                filename).toString().replace('\\', '/');
        fileStorageService.move(photo.getRelativePath(), newPath);
        photo.relocate(newPath, imageType);
        projectPhotoRepository.saveAndFlush(photo);
    }

    private ProjectPhoto getCurrentCover(Project project) {
        UUID photoId = project.getCoverPhotoId();
        if (photoId == null) {
            return null;
        }
        return requirePhoto(project.getId(), photoId);
    }

    private ProjectPhoto requirePhoto(UUID projectId, UUID photoId) {
        return projectPhotoRepository.findByIdAndProject_Id(photoId, projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, PHOTO_NOT_FOUND));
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
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project step not found"));
    }
}
