package com.example.backend.controller;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.example.backend.scheme.dto.CreatePaintingSchemeRequest;
import com.example.backend.scheme.dto.PaintingSchemeResponse;
import com.example.backend.scheme.dto.PaintingSchemeStepRequest;
import com.example.backend.scheme.dto.PaintingSchemeStepResponse;
import com.example.backend.scheme.dto.ReorderPaintingSchemeStepsRequest;
import com.example.backend.scheme.dto.ReorderedPaintingSchemeStepsResponse;
import com.example.backend.scheme.dto.SetPaintingSchemeStepPaintsRequest;
import com.example.backend.scheme.dto.UpdatePaintingSchemeRequest;
import com.example.backend.service.PaintingSchemeService;
import com.example.backend.storage.StoredFile;

@RestController
@RequestMapping("/api/painting-schemes")
public class PaintingSchemeController {

    private final PaintingSchemeService paintingSchemeService;

    public PaintingSchemeController(PaintingSchemeService paintingSchemeService) {
        this.paintingSchemeService = paintingSchemeService;
    }

    @GetMapping
    public List<PaintingSchemeResponse> getSchemes(JwtAuthenticationToken authentication) {
        return paintingSchemeService.getSchemes(currentUserId(authentication));
    }

    @GetMapping("/{schemeId}")
    public PaintingSchemeResponse getScheme(
            @PathVariable UUID schemeId,
            JwtAuthenticationToken authentication) {
        return paintingSchemeService.getScheme(currentUserId(authentication), schemeId);
    }

    @GetMapping("/{schemeId}/preview")
    public ResponseEntity<Resource> getPreview(
            @PathVariable UUID schemeId,
            JwtAuthenticationToken authentication) {
        return imageResponse(paintingSchemeService.getPreview(currentUserId(authentication), schemeId));
    }

    @PutMapping(value = "/{schemeId}/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public PaintingSchemeResponse uploadPreview(
            @PathVariable UUID schemeId,
            @RequestParam("file") MultipartFile file,
            JwtAuthenticationToken authentication) {
        return paintingSchemeService.uploadPreview(currentUserId(authentication), schemeId, file);
    }

    @DeleteMapping("/{schemeId}/preview")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePreview(
            @PathVariable UUID schemeId,
            JwtAuthenticationToken authentication) {
        paintingSchemeService.deletePreview(currentUserId(authentication), schemeId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PaintingSchemeResponse createScheme(
            @Valid @RequestBody CreatePaintingSchemeRequest request,
            JwtAuthenticationToken authentication) {
        return paintingSchemeService.createScheme(currentUserId(authentication), request);
    }

    @PutMapping("/{schemeId}")
    public PaintingSchemeResponse updateScheme(
            @PathVariable UUID schemeId,
            @Valid @RequestBody UpdatePaintingSchemeRequest request,
            JwtAuthenticationToken authentication) {
        return paintingSchemeService.updateScheme(currentUserId(authentication), schemeId, request);
    }

    @DeleteMapping("/{schemeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteScheme(
            @PathVariable UUID schemeId,
            JwtAuthenticationToken authentication) {
        paintingSchemeService.deleteScheme(currentUserId(authentication), schemeId);
    }

    @GetMapping("/{schemeId}/steps")
    public List<PaintingSchemeStepResponse> getSchemeSteps(
            @PathVariable UUID schemeId,
            JwtAuthenticationToken authentication) {
        return paintingSchemeService.getSchemeSteps(currentUserId(authentication), schemeId);
    }

    @PostMapping("/{schemeId}/steps")
    @ResponseStatus(HttpStatus.CREATED)
    public PaintingSchemeStepResponse createSchemeStep(
            @PathVariable UUID schemeId,
            @Valid @RequestBody PaintingSchemeStepRequest request,
            JwtAuthenticationToken authentication) {
        return paintingSchemeService.createSchemeStep(currentUserId(authentication), schemeId, request);
    }

    @PutMapping("/{schemeId}/steps/reorder")
    public ReorderedPaintingSchemeStepsResponse reorderSchemeSteps(
            @PathVariable UUID schemeId,
            @Valid @RequestBody ReorderPaintingSchemeStepsRequest request,
            JwtAuthenticationToken authentication) {
        return new ReorderedPaintingSchemeStepsResponse(
                paintingSchemeService.reorderSchemeSteps(currentUserId(authentication), schemeId, request));
    }

    @PutMapping("/{schemeId}/steps/{stepId}")
    public PaintingSchemeStepResponse updateSchemeStep(
            @PathVariable UUID schemeId,
            @PathVariable UUID stepId,
            @Valid @RequestBody PaintingSchemeStepRequest request,
            JwtAuthenticationToken authentication) {
        return paintingSchemeService.updateSchemeStep(
                currentUserId(authentication), schemeId, stepId, request);
    }

    @PutMapping("/{schemeId}/steps/{stepId}/paints")
    public PaintingSchemeStepResponse setSchemeStepPaints(
            @PathVariable UUID schemeId,
            @PathVariable UUID stepId,
            @Valid @RequestBody SetPaintingSchemeStepPaintsRequest request,
            JwtAuthenticationToken authentication) {
        return paintingSchemeService.setSchemeStepPaints(
                currentUserId(authentication), schemeId, stepId, request);
    }

    @DeleteMapping("/{schemeId}/steps/{stepId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteSchemeStep(
            @PathVariable UUID schemeId,
            @PathVariable UUID stepId,
            JwtAuthenticationToken authentication) {
        paintingSchemeService.deleteSchemeStep(currentUserId(authentication), schemeId, stepId);
    }

    private UUID currentUserId(JwtAuthenticationToken authentication) {
        return UUID.fromString(authentication.getToken().getSubject());
    }

    private ResponseEntity<Resource> imageResponse(StoredFile file) {
        return ResponseEntity.ok()
                .contentType(file.mediaType())
                .contentLength(file.size())
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.VARY, HttpHeaders.AUTHORIZATION)
                .body(file.resource());
    }
}
