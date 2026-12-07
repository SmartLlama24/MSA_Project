package com.example.backend.controller;

import java.util.UUID;

import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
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

import com.example.backend.project.dto.SetProjectCoverRequest;
import com.example.backend.service.ProjectPhotoService;
import com.example.backend.storage.StoredFile;

@RestController
@RequestMapping("/api/projects/{projectId}/cover")
public class ProjectCoverController {

    private final ProjectPhotoService projectPhotoService;

    public ProjectCoverController(ProjectPhotoService projectPhotoService) {
        this.projectPhotoService = projectPhotoService;
    }

    @GetMapping
    public ResponseEntity<Resource> getCover(
            @PathVariable UUID projectId,
            JwtAuthenticationToken authentication) {
        return imageResponse(projectPhotoService.getCoverContent(currentUserId(authentication), projectId));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public com.example.backend.project.dto.ProjectPhotoResponse uploadCover(
            @PathVariable UUID projectId,
            @RequestParam("file") MultipartFile file,
            JwtAuthenticationToken authentication) {
        return projectPhotoService.uploadCover(currentUserId(authentication), projectId, file);
    }

    @PutMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void setCover(
            @PathVariable UUID projectId,
            @RequestBody SetProjectCoverRequest request,
            JwtAuthenticationToken authentication) {
        projectPhotoService.setCover(currentUserId(authentication), projectId, request.photoId());
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCover(
            @PathVariable UUID projectId,
            JwtAuthenticationToken authentication) {
        projectPhotoService.deleteCover(currentUserId(authentication), projectId);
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
