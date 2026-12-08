package com.example.backend.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.backend.catalog.dto.PaintRangeResponse;
import com.example.backend.service.PaintRangeService;

@RestController
@RequestMapping("/api/paint-brands/{brandId}/ranges")
public class PaintRangeController {

    private final PaintRangeService paintRangeService;

    public PaintRangeController(PaintRangeService paintRangeService) {
        this.paintRangeService = paintRangeService;
    }

    @GetMapping
    public List<PaintRangeResponse> getRangesForBrand(@PathVariable UUID brandId) {
        return paintRangeService.getRangesForBrand(brandId);
    }
}
