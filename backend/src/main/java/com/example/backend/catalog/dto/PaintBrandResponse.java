package com.example.backend.catalog.dto;

import java.time.Instant;
import java.util.UUID;

public record PaintBrandResponse(
        UUID id,
        String name,
        Instant createdAt,
        String logoPath,
        String representativeHexColor) {
}
