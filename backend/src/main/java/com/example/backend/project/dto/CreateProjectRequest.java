package com.example.backend.project.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

public record CreateProjectRequest(
        @NotBlank String name,
        @NotBlank String subject,
        UUID sourceSchemeId) {
}
