package com.example.backend.catalog.dto;

import java.time.Instant;
import java.util.UUID;

public record UserPaintResponse(
        UUID paintId,
        String status,
        Instant createdAt,
        Instant updatedAt,
        PaintResponse paint) {
}
