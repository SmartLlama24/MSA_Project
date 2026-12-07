package com.example.backend.scheme.dto;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotNull;

public record SetPaintingSchemeStepPaintsRequest(@NotNull List<@NotNull UUID> paintIds) {
}
