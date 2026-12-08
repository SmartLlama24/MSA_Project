package com.example.backend.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import com.example.backend.catalog.dto.PaintBrandSummary;
import com.example.backend.catalog.dto.PaintRangeSummary;
import com.example.backend.catalog.dto.PaintResponse;
import com.example.backend.service.PaintService;

class PaintControllerTest {

    private final PaintService service = mock(PaintService.class);
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new PaintController(service)).build();
    private final UUID paintId = UUID.fromString("123e4567-e89b-12d3-a456-426614174000");
    private final UUID brandId = UUID.fromString("123e4567-e89b-12d3-a456-426614174001");
    private final UUID rangeId = UUID.fromString("123e4567-e89b-12d3-a456-426614174002");

    @BeforeEach
    void setUp() {
        PaintResponse paint = new PaintResponse(
                paintId,
                "Mephiston Red",
                "Base",
                "#C1232A",
                Instant.parse("2026-01-01T12:00:00Z"),
                new PaintBrandSummary(brandId, "Vallejo"),
                new PaintRangeSummary(rangeId, "Game Color"));
        when(service.getPaints(null, null, null)).thenReturn(List.of(paint));
        when(service.getPaintById(paintId)).thenReturn(paint);
        when(service.getPaintById(brandId))
                .thenThrow(new ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));
    }

    @Test
    void returnsPaintsAsJson() throws Exception {
        mockMvc.perform(get("/api/paints"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(paintId.toString()))
                .andExpect(jsonPath("$[0].name").value("Mephiston Red"))
                .andExpect(jsonPath("$[0].paintType").value("Base"))
                .andExpect(jsonPath("$[0].hexColor").value("#C1232A"))
                .andExpect(jsonPath("$[0].brand.id").value(brandId.toString()))
                .andExpect(jsonPath("$[0].brand.name").value("Vallejo"))
                .andExpect(jsonPath("$[0].range.id").value(rangeId.toString()))
                .andExpect(jsonPath("$[0].range.name").value("Game Color"));
    }

    @Test
    void acceptsBrandAndSearchFilters() throws Exception {
        when(service.getPaints(brandId, rangeId, "red")).thenReturn(List.of());

        mockMvc.perform(get("/api/paints")
                        .param("brandId", brandId.toString())
                        .param("rangeId", rangeId.toString())
                        .param("search", "red"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());

        verify(service).getPaints(brandId, rangeId, "red");
    }

    @Test
    void returnsPaintById() throws Exception {
        mockMvc.perform(get("/api/paints/{id}", paintId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(paintId.toString()));
    }

    @Test
    void returnsNotFoundForUnknownPaintId() throws Exception {
        mockMvc.perform(get("/api/paints/{id}", brandId))
                .andExpect(status().isNotFound());
    }
}
