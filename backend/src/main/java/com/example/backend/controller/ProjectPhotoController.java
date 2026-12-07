package com.example.backend.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.core.io.Resource;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.example.backend.project.dto.ProjectPhotoResponse;
import com.example.backend.service.ProjectPhotoService;
import com.example.backend.storage.StoredFile;

@RestController
@RequestMapping("/api/projects/{projectId}/photos")
public class ProjectPhotoController {

    private final ProjectPhotoService projectPhotoService;

    public ProjectPhotoController(ProjectPhotoService projectPhotoService) {
        this.projectPhotoService = projectPhotoService;
    }

    @GetMapping
    public List<ProjectPhotoResponse> getPhotos(
            @PathVariable UUID projectId,
            @RequestParam(required = false) UUID stepId,
            JwtAuthenticationToken authentication) {
        return projectPhotoService.getPhotos(currentUserId(authentication), projectId, stepId);
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectPhotoResponse uploadPhoto(
            @PathVariable UUID projectId,
            @RequestParam(required = false) UUID stepId,
            @RequestParam("file") MultipartFile file,
            JwtAuthenticationToken authentication) {
        return projectPhotoService.uploadPhoto(currentUserId(authentication), projectId, stepId, file);
    }

    @GetMapping("/{photoId}/content")
    public ResponseEntity<Resource> getPhotoContent(
            @PathVariable UUID projectId,
            @PathVariable UUID photoId,
            JwtAuthenticationToken authentication) {
        return imageResponse(projectPhotoService.getPhotoContent(
                currentUserId(authentication), projectId, photoId));
    }

    @DeleteMapping("/{photoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePhoto(
            @PathVariable UUID projectId,
            @PathVariable UUID photoId,
            JwtAuthenticationToken authentication) {
        projectPhotoService.deletePhoto(currentUserId(authentication), projectId, photoId);
    }

    private ResponseEntity<Resource> imageResponse(StoredFile file) {
        return ResponseEntity.ok()
                .contentType(file.mediaType())
                .contentLength(file.size())
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.VARY, HttpHeaders.AUTHORIZATION)
                .body(file.resource());
    }

    private UUID currentUserId(JwtAuthenticationToken authentication) {
        return UUID.fromString(authentication.getToken().getSubject());
    }
}
