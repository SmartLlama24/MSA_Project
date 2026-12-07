package com.example.backend.scheme.dto;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotNull;

public record ReorderPaintingSchemeStepsRequest(@NotNull List<@NotNull UUID> orderedStepIds) {
}
