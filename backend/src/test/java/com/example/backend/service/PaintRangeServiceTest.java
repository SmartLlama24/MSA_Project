package com.example.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.example.backend.entity.PaintBrand;
import com.example.backend.entity.PaintRange;
import com.example.backend.repository.PaintBrandRepository;
import com.example.backend.repository.PaintRangeRepository;

class PaintRangeServiceTest {

    private final PaintBrandRepository brandRepository = mock(PaintBrandRepository.class);
    private final PaintRangeRepository rangeRepository = mock(PaintRangeRepository.class);
    private final PaintRangeService service = new PaintRangeService(brandRepository, rangeRepository);
    private final UUID brandId = UUID.fromString("123e4567-e89b-12d3-a456-426614174001");

    @Test
    void retrievesRangesForExistingBrand() {
        PaintBrand brand = mock(PaintBrand.class);
        when(brand.getId()).thenReturn(brandId);
        PaintRange range = mock(PaintRange.class);
        when(range.getId()).thenReturn(UUID.fromString("123e4567-e89b-12d3-a456-426614174002"));
        when(range.getBrand()).thenReturn(brand);
        when(range.getName()).thenReturn("Citadel Colour");
        when(brandRepository.existsById(brandId)).thenReturn(true);
        when(rangeRepository.findAllByBrand_IdOrderByNameAsc(brandId)).thenReturn(List.of(range));

        var ranges = service.getRangesForBrand(brandId);

        assertEquals(1, ranges.size());
        assertEquals(brandId, ranges.get(0).brandId());
        assertEquals("Citadel Colour", ranges.get(0).name());
        verify(rangeRepository).findAllByBrand_IdOrderByNameAsc(brandId);
    }

    @Test
    void returnsNotFoundForUnknownBrand() {
        when(brandRepository.existsById(brandId)).thenReturn(false);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.getRangesForBrand(brandId));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }
}
