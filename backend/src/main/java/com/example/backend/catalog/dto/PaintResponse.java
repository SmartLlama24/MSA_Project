package com.example.backend.catalog.dto;

import java.time.Instant;
import java.util.UUID;

import com.example.backend.entity.Paint;

public record PaintResponse(
        UUID id,
        String name,
        String paintType,
        String hexColor,
        Instant createdAt,
        PaintBrandSummary brand,
        PaintRangeSummary range) {

    public static PaintResponse from(Paint paint) {
        var paintRange = paint.getPaintRange();
        return new PaintResponse(
                paint.getId(),
                paint.getName(),
                paint.getPaintType(),
                paint.getHexColor(),
                paint.getCreatedAt(),
                new PaintBrandSummary(paint.getBrand().getId(), paint.getBrand().getName()),
                paintRange == null
                        ? null
                        : new PaintRangeSummary(paintRange.getId(), paintRange.getName()));
    }
}
