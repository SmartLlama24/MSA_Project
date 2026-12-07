package com.example.backend.scheme.dto;

import jakarta.validation.constraints.NotBlank;

public record CreatePaintingSchemeRequest(
        @NotBlank String name,
        String description) {
}
