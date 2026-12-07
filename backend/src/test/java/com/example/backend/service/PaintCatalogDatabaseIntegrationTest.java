package com.example.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.example.backend.TestJwtProperties;
import com.example.backend.catalog.dto.PaintResponse;
import com.example.backend.service.PaintBrandService;

@SpringBootTest
class PaintCatalogDatabaseIntegrationTest extends TestJwtProperties {

    @Autowired
    private PaintService paintService;

    @Autowired
    private PaintBrandService paintBrandService;

    @Test
    void retrievesPaintsByIdBrandAndNameFromPostgres() {
        List<PaintResponse> allPaints = paintService.getPaints(null, null);
        assertFalse(allPaints.isEmpty());

        PaintResponse sample = allPaints.get(0);
        assertEquals(sample.id(), paintService.getPaintById(sample.id()).id());

        List<PaintResponse> brandPaints = paintService.getPaints(sample.brand().id(), null);
        assertTrue(containsPaint(brandPaints, sample));

        String search = sample.name().substring(0, Math.min(3, sample.name().length()))
                .toUpperCase(Locale.ROOT);
        assertTrue(containsPaint(paintService.getPaints(null, search), sample));
        assertTrue(containsPaint(paintService.getPaints(sample.brand().id(), search), sample));
        assertTrue(containsPaint(
                paintService.getPaints(null, sample.paintType()),
                sample));
    }

    @Test
    void retrievesBrandsAndIndividualBrandDetailsFromPostgres() {
        var brands = paintBrandService.getAllPaintBrands();
        assertFalse(brands.isEmpty());

        var sample = brands.get(0);
        assertEquals(sample.id(), paintBrandService.getPaintBrand(sample.id()).id());
    }

    private boolean containsPaint(List<PaintResponse> paints, PaintResponse expected) {
        return paints.stream().anyMatch(paint -> paint.id().equals(expected.id()));
    }
}
