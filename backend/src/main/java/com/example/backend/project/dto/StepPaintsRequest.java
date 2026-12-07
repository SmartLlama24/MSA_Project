package com.example.backend.project.dto;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotNull;

public record StepPaintsRequest(@NotNull List<@NotNull UUID> paintIds) {
}
