package com.example.backend.controller;

import java.util.UUID;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.backend.service.PaintBrandService;
import com.example.backend.storage.StoredFile;

@RestController
@RequestMapping("/api/brands")
public class BrandLogoController {

    private final PaintBrandService paintBrandService;

    public BrandLogoController(PaintBrandService paintBrandService) {
        this.paintBrandService = paintBrandService;
    }

    @GetMapping("/{brandId}/logo")
    public ResponseEntity<org.springframework.core.io.Resource> getBrandLogo(
            @PathVariable UUID brandId) {
        StoredFile file = paintBrandService.getLogo(brandId);
        return ResponseEntity.ok()
                .contentType(file.mediaType())
                .contentLength(file.size())
                .cacheControl(CacheControl.noCache().cachePublic().maxAge(java.time.Duration.ofHours(1)))
                .body(file.resource());
    }
}
