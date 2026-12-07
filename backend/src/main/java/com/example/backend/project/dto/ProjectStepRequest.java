package com.example.backend.project.dto;

import jakarta.validation.constraints.NotBlank;

public record ProjectStepRequest(
        @NotBlank String title,
        @NotBlank String instructions) {
}
