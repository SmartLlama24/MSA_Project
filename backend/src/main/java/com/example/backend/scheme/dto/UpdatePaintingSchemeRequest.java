package com.example.backend.scheme.dto;

import jakarta.validation.constraints.NotBlank;

public record UpdatePaintingSchemeRequest(
        @NotBlank String name,
        String description) {
}
