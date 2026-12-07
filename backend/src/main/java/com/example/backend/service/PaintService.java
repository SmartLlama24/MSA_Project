package com.example.backend.service;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.example.backend.catalog.dto.PaintResponse;
import com.example.backend.entity.Paint;
import com.example.backend.repository.PaintRepository;

@Service
public class PaintService {

    private final PaintRepository paintRepository;

    public PaintService(PaintRepository paintRepository) {
        this.paintRepository = paintRepository;
    }

    public List<PaintResponse> getPaints(UUID brandId, String search) {
        boolean hasSearch = search != null && !search.isBlank();
        String normalizedSearch = hasSearch ? search.trim() : null;

        List<Paint> paints;
        if (brandId != null && hasSearch) {
            paints = paintRepository.searchCatalogPaintsByBrand(brandId, normalizedSearch);
        } else if (brandId != null) {
            paints = paintRepository.findAllByBrand_IdOrderByNameAsc(brandId);
        } else if (hasSearch) {
            paints = paintRepository.searchCatalogPaints(normalizedSearch);
        } else {
            paints = paintRepository.findAllByOrderByNameAsc();
        }
        return paints.stream().map(PaintResponse::from).toList();
    }

    public PaintResponse getPaintById(UUID id) {
        return paintRepository.findById(id)
                .map(PaintResponse::from)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Paint not found"));
    }
}
