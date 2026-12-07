package com.example.backend.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.backend.catalog.dto.PaintBrandResponse;
import com.example.backend.service.PaintBrandService;

@RestController
@RequestMapping("/api/paint-brands")
public class PaintBrandController {

    private final PaintBrandService paintBrandService;

    public PaintBrandController(PaintBrandService paintBrandService) {
        this.paintBrandService = paintBrandService;
    }

    @GetMapping
    public List<PaintBrandResponse> getAllPaintBrands() {
        return paintBrandService.getAllPaintBrands();
    }

    @GetMapping("/{brandId}")
    public PaintBrandResponse getPaintBrand(@PathVariable UUID brandId) {
        return paintBrandService.getPaintBrand(brandId);
    }
}
