package com.example.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import com.example.backend.catalog.dto.PaintResponse;
import com.example.backend.entity.Paint;
import com.example.backend.entity.PaintBrand;
import com.example.backend.repository.PaintRepository;

class PaintServiceTest {

    private final PaintRepository repository = mock(PaintRepository.class);
    private final PaintService service = new PaintService(repository);
    private final UUID brandId = UUID.fromString("123e4567-e89b-12d3-a456-426614174001");
    private final Paint paint = mockPaint();

    @Test
    void getsAllPaintsWhenNoFiltersAreProvided() {
        when(repository.findCatalogPaints(null, null, "")).thenReturn(List.of(paint));

        List<PaintResponse> paints = service.getPaints(null, null, null);

        assertEquals(1, paints.size());
        assertEquals(paintId(), paints.get(0).id());
        verify(repository).findCatalogPaints(null, null, "");
    }

    @Test
    void filtersByBrandRangeAndSearchTogether() {
        UUID rangeId = UUID.fromString("123e4567-e89b-12d3-a456-426614174002");
        when(repository.findCatalogPaints(brandId, rangeId, "red")).thenReturn(List.of());

        service.getPaints(brandId, rangeId, "  red  ");

        verify(repository).findCatalogPaints(brandId, rangeId, "red");
    }

    @Test
    void filtersByNameWhenOnlySearchIsProvided() {
        when(repository.findCatalogPaints(null, null, "red")).thenReturn(List.of());

        service.getPaints(null, null, "red");

        verify(repository).findCatalogPaints(null, null, "red");
    }

    @Test
    void ignoresBlankSearchAndFiltersByBrand() {
        when(repository.findCatalogPaints(brandId, null, "")).thenReturn(List.of());

        service.getPaints(brandId, null, "   ");

        verify(repository).findCatalogPaints(brandId, null, "");
    }

    @Test
    void returnsNotFoundWhenPaintIdDoesNotExist() {
        UUID id = paintId();
        when(repository.findById(id)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.getPaintById(id));

        assertEquals(404, exception.getStatusCode().value());
    }

    private Paint mockPaint() {
        PaintBrand brand = mock(PaintBrand.class);
        when(brand.getId()).thenReturn(brandId);
        when(brand.getName()).thenReturn("Citadel");

        Paint paint = mock(Paint.class);
        when(paint.getId()).thenReturn(paintId());
        when(paint.getBrand()).thenReturn(brand);
        when(paint.getName()).thenReturn("Mephiston Red");
        when(paint.getPaintType()).thenReturn("Base");
        return paint;
    }

    private UUID paintId() {
        return UUID.fromString("123e4567-e89b-12d3-a456-426614174000");
    }
}
