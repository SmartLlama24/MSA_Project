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

import com.example.backend.project.dto.ProjectStepRequest;
import com.example.backend.project.dto.ProjectStepResponse;
import com.example.backend.project.dto.ReorderProjectStepsRequest;
import com.example.backend.project.dto.ReorderedProjectStepsResponse;
import com.example.backend.project.dto.StepCompletionRequest;
import com.example.backend.project.dto.StepPaintsRequest;
import com.example.backend.service.ProjectService;

@RestController
@RequestMapping("/api/projects/{projectId}/steps")
public class ProjectStepController {

    private final ProjectService projectService;

    public ProjectStepController(ProjectService projectService) {
        this.projectService = projectService;
    }

    @GetMapping
    public List<ProjectStepResponse> getProjectSteps(
            @PathVariable UUID projectId,
            JwtAuthenticationToken authentication) {
        return projectService.getProjectSteps(currentUserId(authentication), projectId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectStepResponse createProjectStep(
            @PathVariable UUID projectId,
            @Valid @RequestBody ProjectStepRequest request,
            JwtAuthenticationToken authentication) {
        return projectService.createProjectStep(currentUserId(authentication), projectId, request);
    }

    @PutMapping("/reorder")
    public ReorderedProjectStepsResponse reorderProjectSteps(
            @PathVariable UUID projectId,
            @Valid @RequestBody ReorderProjectStepsRequest request,
            JwtAuthenticationToken authentication) {
        return new ReorderedProjectStepsResponse(
                projectService.reorderProjectSteps(currentUserId(authentication), projectId, request));
    }

    @PutMapping("/{stepId}")
    public ProjectStepResponse updateProjectStep(
            @PathVariable UUID projectId,
            @PathVariable UUID stepId,
            @Valid @RequestBody ProjectStepRequest request,
            JwtAuthenticationToken authentication) {
        return projectService.updateProjectStep(
                currentUserId(authentication), projectId, stepId, request);
    }

    @PutMapping("/{stepId}/completion")
    public ProjectStepResponse setStepCompletion(
            @PathVariable UUID projectId,
            @PathVariable UUID stepId,
            @Valid @RequestBody StepCompletionRequest request,
            JwtAuthenticationToken authentication) {
        return projectService.setStepCompletion(
                currentUserId(authentication), projectId, stepId, request.isCompleted());
    }

    @PutMapping("/{stepId}/paints")
    public ProjectStepResponse setStepPaints(
            @PathVariable UUID projectId,
            @PathVariable UUID stepId,
            @Valid @RequestBody StepPaintsRequest request,
            JwtAuthenticationToken authentication) {
        return projectService.setStepPaints(
                currentUserId(authentication), projectId, stepId, request.paintIds());
    }

    @DeleteMapping("/{stepId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteProjectStep(
            @PathVariable UUID projectId,
            @PathVariable UUID stepId,
            JwtAuthenticationToken authentication) {
        projectService.deleteProjectStep(currentUserId(authentication), projectId, stepId);
    }

    private UUID currentUserId(JwtAuthenticationToken authentication) {
        return UUID.fromString(authentication.getToken().getSubject());
    }
}
