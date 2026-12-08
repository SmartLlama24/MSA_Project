package com.example.backend.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import com.example.backend.catalog.dto.PaintRangeResponse;
import com.example.backend.service.PaintRangeService;

class PaintRangeControllerTest {

    @Test
    void returnsOnlyBrandScopedRangeDetails() throws Exception {
        PaintRangeService service = mock(PaintRangeService.class);
        UUID brandId = UUID.fromString("123e4567-e89b-12d3-a456-426614174001");
        UUID rangeId = UUID.fromString("123e4567-e89b-12d3-a456-426614174002");
        when(service.getRangesForBrand(brandId))
                .thenReturn(List.of(new PaintRangeResponse(rangeId, brandId, "Citadel Colour")));
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new PaintRangeController(service)).build();

        mockMvc.perform(get("/api/paint-brands/{brandId}/ranges", brandId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(rangeId.toString()))
                .andExpect(jsonPath("$[0].brandId").value(brandId.toString()))
                .andExpect(jsonPath("$[0].name").value("Citadel Colour"));
    }

    @Test
    void returnsNotFoundForUnknownBrand() throws Exception {
        PaintRangeService service = mock(PaintRangeService.class);
        UUID brandId = UUID.fromString("123e4567-e89b-12d3-a456-426614174001");
        when(service.getRangesForBrand(brandId))
                .thenThrow(new ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new PaintRangeController(service)).build();

        mockMvc.perform(get("/api/paint-brands/{brandId}/ranges", brandId))
                .andExpect(status().isNotFound());
    }
}
