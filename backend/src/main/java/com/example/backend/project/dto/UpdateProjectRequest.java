package com.example.backend.project.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record UpdateProjectRequest(
        @NotBlank String name,
        @NotBlank String subject,
        @NotBlank @Pattern(regexp = "^(planned|in_progress|completed)$") String status,
        @NotNull @DecimalMin("0.0") @DecimalMax("1.0") BigDecimal progress) {
}
