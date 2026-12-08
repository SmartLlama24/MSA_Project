package com.example.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import com.example.backend.TestJwtProperties;
import com.example.backend.catalog.dto.PaintResponse;
import com.example.backend.service.PaintBrandService;

@SpringBootTest
class PaintCatalogDatabaseIntegrationTest extends TestJwtProperties {

    @Autowired
    private PaintService paintService;

    @Autowired
    private PaintBrandService paintBrandService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @PersistenceContext
    private EntityManager entityManager;

    @Test
    void retrievesPaintsByIdBrandAndNameFromPostgres() {
        List<PaintResponse> allPaints = paintService.getPaints(null, null, null);
        assertFalse(allPaints.isEmpty());

        PaintResponse sample = allPaints.get(0);
        assertEquals(sample.id(), paintService.getPaintById(sample.id()).id());

        List<PaintResponse> brandPaints = paintService.getPaints(sample.brand().id(), null, null);
        assertTrue(containsPaint(brandPaints, sample));

        String search = sample.name().substring(0, Math.min(3, sample.name().length()))
                .toUpperCase(Locale.ROOT);
        assertTrue(containsPaint(paintService.getPaints(null, null, search), sample));
        assertTrue(containsPaint(paintService.getPaints(sample.brand().id(), null, search), sample));
        assertTrue(containsPaint(
                paintService.getPaints(null, null, sample.paintType()),
                sample));
    }

    @Test
    void retrievesBrandsAndIndividualBrandDetailsFromPostgres() {
        var brands = paintBrandService.getAllPaintBrands();
        assertFalse(brands.isEmpty());

        var sample = brands.get(0);
        assertEquals(sample.id(), paintBrandService.getPaintBrand(sample.id()).id());
    }

    @Test
    @Transactional
    void filtersPaintsByBrandAndRangeInPostgres() {
        PaintResponse sample = paintService.getPaints(null, null, null).get(0);
        UUID rangeId = UUID.randomUUID();
        jdbcTemplate.update(
                "insert into public.paint_ranges (id, brand_id, name) values (?, ?, ?)",
                rangeId,
                sample.brand().id(),
                "Integration range " + rangeId);
        jdbcTemplate.update(
                "update public.paints set range_id = ? where id = ?",
                rangeId,
                sample.id());
        entityManager.clear();

        List<PaintResponse> rangePaints = paintService.getPaints(sample.brand().id(), rangeId, null);

        assertEquals(List.of(sample.id()), rangePaints.stream().map(PaintResponse::id).toList());
        assertEquals("Integration range " + rangeId, rangePaints.get(0).range().name());
        assertTrue(paintService.getPaints(UUID.randomUUID(), rangeId, null).isEmpty());
        assertEquals(
                List.of(sample.id()),
                paintService.getPaints(sample.brand().id(), null, "integration range")
                        .stream()
                        .map(PaintResponse::id)
                        .toList());
    }

    private boolean containsPaint(List<PaintResponse> paints, PaintResponse expected) {
        return paints.stream().anyMatch(paint -> paint.id().equals(expected.id()));
    }
}
