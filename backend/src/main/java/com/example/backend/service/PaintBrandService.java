package com.example.backend.service;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.example.backend.catalog.dto.PaintBrandResponse;
import com.example.backend.entity.PaintBrand;
import com.example.backend.repository.PaintBrandRepository;
import com.example.backend.storage.ImageStorage;
import com.example.backend.storage.StoredFile;

@Service
public class PaintBrandService {

    private final PaintBrandRepository paintBrandRepository;
    private final ImageStorage fileStorageService;

    public PaintBrandService(
            PaintBrandRepository paintBrandRepository,
            ImageStorage fileStorageService) {
        this.paintBrandRepository = paintBrandRepository;
        this.fileStorageService = fileStorageService;
    }

    public List<PaintBrandResponse> getAllPaintBrands() {
        return paintBrandRepository.findCatalogBrands();
    }

    public PaintBrandResponse getPaintBrand(UUID brandId) {
        return paintBrandRepository.findCatalogBrandById(brandId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Paint brand not found"));
    }

    public StoredFile getLogo(UUID brandId) {
        PaintBrand brand = paintBrandRepository.findById(brandId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Paint brand not found"));
        if (brand.getLogoPath() == null || brand.getLogoPath().isBlank()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Paint brand logo not found");
        }
        return fileStorageService.loadBrandLogo(brand.getLogoPath());
    }
}
