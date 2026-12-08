package com.example.backend.catalog.dto;

import java.util.UUID;

import com.example.backend.entity.PaintRange;

public record PaintRangeResponse(UUID id, UUID brandId, String name) {

    public static PaintRangeResponse from(PaintRange paintRange) {
        return new PaintRangeResponse(
                paintRange.getId(),
                paintRange.getBrand().getId(),
                paintRange.getName());
    }
}
