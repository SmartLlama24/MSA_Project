package com.example.backend.project.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateProjectFromSchemeRequest(
        @NotBlank String name,
        @NotBlank String subject,
        @NotNull UUID schemeId) {
}
