package com.example.backend.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.backend.catalog.dto.PaintResponse;
import com.example.backend.service.PaintService;

@RestController
@RequestMapping("/api/paints")
public class PaintController {

    private final PaintService paintService;

    public PaintController(PaintService paintService) {
        this.paintService = paintService;
    }

    @GetMapping
    public List<PaintResponse> getPaints(
            @RequestParam(required = false) UUID brandId,
            @RequestParam(required = false) UUID rangeId,
            @RequestParam(required = false) String search) {
        return paintService.getPaints(brandId, rangeId, search);
    }

    @GetMapping("/{id}")
    public PaintResponse getPaintById(@PathVariable UUID id) {
        return paintService.getPaintById(id);
    }
}
