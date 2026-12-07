package com.example.backend.scheme.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record PaintingSchemeStepRequest(
        @NotBlank String title,
        @NotNull String description) {
}
