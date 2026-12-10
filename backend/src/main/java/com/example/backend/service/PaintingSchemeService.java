package com.example.backend.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.EntityManager;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.example.backend.entity.Paint;
import com.example.backend.entity.PaintingScheme;
import com.example.backend.entity.PaintingSchemeStep;
import com.example.backend.repository.PaintRepository;
import com.example.backend.repository.PaintingSchemeRepository;
import com.example.backend.repository.PaintingSchemeStepRepository;
import com.example.backend.scheme.dto.CreatePaintingSchemeRequest;
import com.example.backend.scheme.dto.PaintingSchemeResponse;
import com.example.backend.scheme.dto.PaintingSchemeStepRequest;
import com.example.backend.scheme.dto.PaintingSchemeStepResponse;
import com.example.backend.scheme.dto.ReorderPaintingSchemeStepsRequest;
import com.example.backend.scheme.dto.SetPaintingSchemeStepPaintsRequest;
import com.example.backend.scheme.dto.UpdatePaintingSchemeRequest;
import com.example.backend.storage.ImageStorage;
import com.example.backend.storage.StoredFile;
import com.example.backend.storage.StoredImage;

@Service
public class PaintingSchemeService {

    private static final String SCHEME_NOT_FOUND = "Painting scheme not found";
    private static final String STEP_NOT_FOUND = "Painting scheme step not found";

    private final PaintingSchemeRepository paintingSchemeRepository;
    private final PaintingSchemeStepRepository paintingSchemeStepRepository;
    private final PaintRepository paintRepository;
    private final EntityManager entityManager;
    private final ImageStorage fileStorageService;

    public PaintingSchemeService(
            PaintingSchemeRepository paintingSchemeRepository,
            PaintingSchemeStepRepository paintingSchemeStepRepository,
            PaintRepository paintRepository,
            EntityManager entityManager,
            ImageStorage fileStorageService) {
        this.paintingSchemeRepository = paintingSchemeRepository;
        this.paintingSchemeStepRepository = paintingSchemeStepRepository;
        this.paintRepository = paintRepository;
        this.entityManager = entityManager;
        this.fileStorageService = fileStorageService;
    }

    @Transactional(readOnly = true)
    public List<PaintingSchemeResponse> getSchemes(UUID userId) {
        List<PaintingScheme> schemes = paintingSchemeRepository.findAllByUserIdOrderByUpdatedAtDesc(userId);
        if (schemes.isEmpty()) {
            return List.of();
        }

        List<UUID> schemeIds = schemes.stream().map(PaintingScheme::getId).toList();
        Map<UUID, List<PaintingSchemeStepResponse>> stepsByScheme = new HashMap<>();
        for (PaintingSchemeStep step : paintingSchemeStepRepository.findAllWithPaintsBySchemeIds(schemeIds)) {
            stepsByScheme.computeIfAbsent(step.getScheme().getId(), ignored -> new ArrayList<>())
                    .add(PaintingSchemeStepResponse.from(step));
        }
        return schemes.stream()
                .map(scheme -> PaintingSchemeResponse.from(
                        scheme,
                        stepsByScheme.getOrDefault(scheme.getId(), List.of())))
                .toList();
    }

    @Transactional(readOnly = true)
    public PaintingSchemeResponse getScheme(UUID userId, UUID schemeId) {
        return toResponse(requireOwnedScheme(userId, schemeId));
    }

    @Transactional
    public PaintingSchemeResponse createScheme(UUID userId, CreatePaintingSchemeRequest request) {
        PaintingScheme scheme = new PaintingScheme(
                userId,
                request.name().trim(),
                trimOrNull(request.description()),
                null);
        scheme = paintingSchemeRepository.saveAndFlush(scheme);
        entityManager.refresh(scheme);
        return toResponse(scheme);
    }

    @Transactional
    public PaintingSchemeResponse updateScheme(
            UUID userId,
            UUID schemeId,
            UpdatePaintingSchemeRequest request) {
        PaintingScheme scheme = requireOwnedSchemeForUpdate(userId, schemeId);
        scheme.updateMetadata(request.name().trim(), trimOrNull(request.description()));
        paintingSchemeRepository.saveAndFlush(scheme);
        entityManager.refresh(scheme);
        return toResponse(scheme);
    }

    @Transactional
    public void deleteScheme(UUID userId, UUID schemeId) {
        PaintingScheme scheme = requireOwnedSchemeForUpdate(userId, schemeId);
        fileStorageService.deleteAfterCommit(scheme.getPreviewRelativePath());
        paintingSchemeRepository.delete(scheme);
        paintingSchemeRepository.flush();
    }

    @Transactional(readOnly = true)
    public StoredFile getPreview(UUID userId, UUID schemeId) {
        PaintingScheme scheme = requireOwnedScheme(userId, schemeId);
        if (scheme.getPreviewRelativePath() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Painting scheme preview not found");
        }
        return fileStorageService.load(scheme.getPreviewRelativePath(), null);
    }

    @Transactional
    public PaintingSchemeResponse uploadPreview(UUID userId, UUID schemeId, MultipartFile file) {
        PaintingScheme scheme = requireOwnedSchemeForUpdate(userId, schemeId);
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "An image file is required");
        }
        StoredImage storedImage;
        try {
            storedImage = fileStorageService.storeSchemePreview(
                    userId,
                    schemeId,
                    file.getBytes(),
                    file.getOriginalFilename());
        } catch (java.io.IOException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Could not read the uploaded image",
                    exception);
        }
        String oldPath = scheme.getPreviewRelativePath();
        scheme.setPreviewRelativePath(storedImage.relativePath());
        paintingSchemeRepository.saveAndFlush(scheme);
        entityManager.refresh(scheme);
        fileStorageService.deleteAfterCommit(oldPath);
        return toResponse(scheme);
    }

    @Transactional
    public void deletePreview(UUID userId, UUID schemeId) {
        PaintingScheme scheme = requireOwnedSchemeForUpdate(userId, schemeId);
        String oldPath = scheme.getPreviewRelativePath();
        if (oldPath == null) {
            return;
        }
        scheme.setPreviewRelativePath(null);
        paintingSchemeRepository.saveAndFlush(scheme);
        fileStorageService.deleteAfterCommit(oldPath);
    }

    @Transactional(readOnly = true)
    public List<PaintingSchemeStepResponse> getSchemeSteps(UUID userId, UUID schemeId) {
        requireOwnedScheme(userId, schemeId);
        return paintingSchemeStepRepository
                .findAllWithPaintsBySchemeIdOrderByStepOrder(schemeId)
                .stream()
                .map(PaintingSchemeStepResponse::from)
                .toList();
    }

    @Transactional
    public PaintingSchemeStepResponse createSchemeStep(
            UUID userId,
            UUID schemeId,
            PaintingSchemeStepRequest request) {
        PaintingScheme scheme = requireOwnedSchemeForUpdate(userId, schemeId);
        List<PaintingSchemeStep> existingSteps = paintingSchemeStepRepository
                .findAllByScheme_IdOrderByStepOrderAsc(schemeId);
        normalizeStepOrder(
                existingSteps,
                existingSteps.stream().map(PaintingSchemeStep::getId).toList());

        PaintingSchemeStep step = new PaintingSchemeStep(
                scheme,
                existingSteps.size() + 1,
                request.title().trim(),
                request.description().trim());
        step = paintingSchemeStepRepository.saveAndFlush(step);
        entityManager.refresh(step);
        return getStepResponse(schemeId, step.getId());
    }

    @Transactional
    public PaintingSchemeStepResponse updateSchemeStep(
            UUID userId,
            UUID schemeId,
            UUID stepId,
            PaintingSchemeStepRequest request) {
        requireOwnedSchemeForUpdate(userId, schemeId);
        PaintingSchemeStep step = requireSchemeStep(schemeId, stepId);
        step.update(request.title().trim(), request.description().trim());
        paintingSchemeStepRepository.saveAndFlush(step);
        entityManager.refresh(step);
        return getStepResponse(schemeId, stepId);
    }

    @Transactional
    public PaintingSchemeStepResponse setSchemeStepPaints(
            UUID userId,
            UUID schemeId,
            UUID stepId,
            SetPaintingSchemeStepPaintsRequest request) {
        requireOwnedSchemeForUpdate(userId, schemeId);
        PaintingSchemeStep step = requireSchemeStep(schemeId, stepId);
        List<UUID> paintIds = request.paintIds();
        if (new HashSet<>(paintIds).size() != paintIds.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Duplicate paint IDs are not allowed");
        }
        List<Paint> paints = paintRepository.findAllById(paintIds);
        if (paints.size() != paintIds.size()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Paint not found");
        }
        step.setPaints(new HashSet<>(paints));
        paintingSchemeStepRepository.saveAndFlush(step);
        entityManager.refresh(step);
        return getStepResponse(schemeId, stepId);
    }

    @Transactional
    public List<PaintingSchemeStepResponse> reorderSchemeSteps(
            UUID userId,
            UUID schemeId,
            ReorderPaintingSchemeStepsRequest request) {
        requireOwnedSchemeForUpdate(userId, schemeId);
        List<PaintingSchemeStep> steps = paintingSchemeStepRepository
                .findAllByScheme_IdOrderByStepOrderAsc(schemeId);
        List<UUID> orderedIds = request.orderedStepIds();
        Set<UUID> existingIds = new HashSet<>();
        for (PaintingSchemeStep step : steps) {
            existingIds.add(step.getId());
        }
        if (orderedIds.size() != steps.size()
                || new HashSet<>(orderedIds).size() != orderedIds.size()
                || !existingIds.equals(new HashSet<>(orderedIds))) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "The reordered step IDs must include every scheme step exactly once");
        }
        normalizeStepOrder(steps, orderedIds);
        return paintingSchemeStepRepository.findAllWithPaintsBySchemeIdOrderByStepOrder(schemeId)
                .stream()
                .map(PaintingSchemeStepResponse::from)
                .toList();
    }

    @Transactional
    public void deleteSchemeStep(UUID userId, UUID schemeId, UUID stepId) {
        requireOwnedSchemeForUpdate(userId, schemeId);
        PaintingSchemeStep step = requireSchemeStep(schemeId, stepId);
        paintingSchemeStepRepository.delete(step);
        paintingSchemeStepRepository.flush();
        List<PaintingSchemeStep> remainingSteps = paintingSchemeStepRepository
                .findAllByScheme_IdOrderByStepOrderAsc(schemeId);
        normalizeStepOrder(
                remainingSteps,
                remainingSteps.stream().map(PaintingSchemeStep::getId).toList());
    }

    private PaintingSchemeResponse toResponse(PaintingScheme scheme) {
        List<PaintingSchemeStepResponse> steps = paintingSchemeStepRepository
                .findAllWithPaintsBySchemeIdOrderByStepOrder(scheme.getId())
                .stream()
                .map(PaintingSchemeStepResponse::from)
                .toList();
        return PaintingSchemeResponse.from(scheme, steps);
    }

    private PaintingScheme requireOwnedScheme(UUID userId, UUID schemeId) {
        return paintingSchemeRepository.findByIdAndUserId(schemeId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, SCHEME_NOT_FOUND));
    }

    private PaintingScheme requireOwnedSchemeForUpdate(UUID userId, UUID schemeId) {
        return paintingSchemeRepository.findOwnedByIdForUpdate(schemeId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, SCHEME_NOT_FOUND));
    }

    private PaintingSchemeStep requireSchemeStep(UUID schemeId, UUID stepId) {
        return paintingSchemeStepRepository.findByIdAndScheme_Id(stepId, schemeId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, STEP_NOT_FOUND));
    }

    private PaintingSchemeStepResponse getStepResponse(UUID schemeId, UUID stepId) {
        return paintingSchemeStepRepository.findWithPaintsByIdAndSchemeId(stepId, schemeId)
                .map(PaintingSchemeStepResponse::from)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, STEP_NOT_FOUND));
    }

    private void normalizeStepOrder(List<PaintingSchemeStep> steps, List<UUID> desiredOrder) {
        if (steps.isEmpty()) {
            return;
        }

        Map<UUID, PaintingSchemeStep> stepsById = new HashMap<>();
        int maxOrder = 0;
        for (PaintingSchemeStep step : steps) {
            stepsById.put(step.getId(), step);
            maxOrder = Math.max(maxOrder, step.getStepOrder());
        }
        List<PaintingSchemeStep> orderedSteps = new ArrayList<>(desiredOrder.size());
        for (UUID stepId : desiredOrder) {
            PaintingSchemeStep step = stepsById.get(stepId);
            if (step == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Step does not belong to this scheme");
            }
            orderedSteps.add(step);
        }

        int temporaryStart = maxOrder + orderedSteps.size() + 1;
        for (int index = 0; index < orderedSteps.size(); index++) {
            orderedSteps.get(index).setStepOrder(temporaryStart + index);
        }
        paintingSchemeStepRepository.saveAllAndFlush(orderedSteps);
        for (int index = 0; index < orderedSteps.size(); index++) {
            orderedSteps.get(index).setStepOrder(index + 1);
        }
        paintingSchemeStepRepository.saveAllAndFlush(orderedSteps);
        for (PaintingSchemeStep step : orderedSteps) {
            entityManager.refresh(step);
        }
    }

    private String trimOrNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
