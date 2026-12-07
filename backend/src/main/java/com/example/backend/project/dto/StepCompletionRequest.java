package com.example.backend.project.dto;

import jakarta.validation.constraints.NotNull;

public record StepCompletionRequest(@NotNull Boolean isCompleted) {
}
