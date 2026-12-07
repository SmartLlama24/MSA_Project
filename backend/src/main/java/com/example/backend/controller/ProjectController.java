package com.example.backend.controller;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.example.backend.project.dto.CreateProjectRequest;
import com.example.backend.project.dto.CreateProjectFromSchemeRequest;
import com.example.backend.project.dto.ProjectResponse;
import com.example.backend.project.dto.UpdateProjectRequest;
import com.example.backend.service.ProjectService;

@RestController
@RequestMapping("/api/projects")
public class ProjectController {

    private final ProjectService projectService;

    public ProjectController(ProjectService projectService) {
        this.projectService = projectService;
    }

    @GetMapping
    public List<ProjectResponse> getProjects(JwtAuthenticationToken authentication) {
        return projectService.getProjects(currentUserId(authentication));
    }

    @GetMapping("/{projectId}")
    public ProjectResponse getProject(
            @PathVariable UUID projectId,
            JwtAuthenticationToken authentication) {
        return projectService.getProject(currentUserId(authentication), projectId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectResponse createProject(
            @Valid @RequestBody CreateProjectRequest request,
            JwtAuthenticationToken authentication) {
        return projectService.createProject(currentUserId(authentication), request);
    }

    @PostMapping("/from-scheme")
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectResponse createProjectFromScheme(
            @Valid @RequestBody CreateProjectFromSchemeRequest request,
            JwtAuthenticationToken authentication) {
        return projectService.createProjectFromScheme(currentUserId(authentication), request);
    }

    @PutMapping("/{projectId}")
    public ProjectResponse updateProject(
            @PathVariable UUID projectId,
            @Valid @RequestBody UpdateProjectRequest request,
            JwtAuthenticationToken authentication) {
        return projectService.updateProject(currentUserId(authentication), projectId, request);
    }

    @DeleteMapping("/{projectId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteProject(
            @PathVariable UUID projectId,
            JwtAuthenticationToken authentication) {
        projectService.deleteProject(currentUserId(authentication), projectId);
    }

    private UUID currentUserId(JwtAuthenticationToken authentication) {
        return UUID.fromString(authentication.getToken().getSubject());
    }
}
