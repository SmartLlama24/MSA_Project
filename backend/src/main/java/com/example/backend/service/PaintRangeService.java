package com.example.backend.service;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.example.backend.catalog.dto.PaintRangeResponse;
import com.example.backend.repository.PaintBrandRepository;
import com.example.backend.repository.PaintRangeRepository;

@Service
public class PaintRangeService {

    private final PaintBrandRepository paintBrandRepository;
    private final PaintRangeRepository paintRangeRepository;

    public PaintRangeService(
            PaintBrandRepository paintBrandRepository,
            PaintRangeRepository paintRangeRepository) {
        this.paintBrandRepository = paintBrandRepository;
        this.paintRangeRepository = paintRangeRepository;
    }

    public List<PaintRangeResponse> getRangesForBrand(UUID brandId) {
        if (!paintBrandRepository.existsById(brandId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Paint brand not found");
        }
        return paintRangeRepository.findAllByBrand_IdOrderByNameAsc(brandId)
                .stream()
                .map(PaintRangeResponse::from)
                .toList();
    }
}
