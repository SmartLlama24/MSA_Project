package com.example.backend.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import com.example.backend.catalog.dto.PaintBrandResponse;
import com.example.backend.service.PaintBrandService;

class PaintBrandControllerTest {

    @Test
    void returnsPaintBrandsAsJson() throws Exception {
        PaintBrandService service = mock(PaintBrandService.class);
        UUID id = UUID.fromString("123e4567-e89b-12d3-a456-426614174000");
        PaintBrandResponse brand = new PaintBrandResponse(
                id,
                "Citadel",
                Instant.parse("2026-01-01T12:00:00Z"),
                "citadel.png",
                "#C1232A");
        when(service.getAllPaintBrands()).thenReturn(List.of(brand));
        when(service.getPaintBrand(id)).thenReturn(brand);
        UUID missingId = UUID.fromString("123e4567-e89b-12d3-a456-426614174001");
        when(service.getPaintBrand(missingId)).thenThrow(
                new ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new PaintBrandController(service)).build();

        mockMvc.perform(get("/api/paint-brands"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(id.toString()))
                .andExpect(jsonPath("$[0].name").value("Citadel"))
                .andExpect(jsonPath("$[0].createdAt").exists())
                .andExpect(jsonPath("$[0].logoPath").value("citadel.png"))
                .andExpect(jsonPath("$[0].representativeHexColor").value("#C1232A"));
        mockMvc.perform(get("/api/paint-brands/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()));
        mockMvc.perform(get("/api/paint-brands/{id}", missingId))
                .andExpect(status().isNotFound());
    }
}
