package com.example.backend.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.backend.catalog.dto.PaintBrandResponse;
import com.example.backend.entity.PaintBrand;

public interface PaintBrandRepository extends JpaRepository<PaintBrand, UUID> {

    @Query("""
            select new com.example.backend.catalog.dto.PaintBrandResponse(
                brand.id, brand.name, brand.createdAt, brand.logoPath, min(paint.hexColor))
            from PaintBrand brand
            left join Paint paint on paint.brand = brand
            group by brand.id, brand.name, brand.createdAt, brand.logoPath
            order by brand.name
            """)
    List<PaintBrandResponse> findCatalogBrands();

    @Query("""
            select new com.example.backend.catalog.dto.PaintBrandResponse(
                brand.id, brand.name, brand.createdAt, brand.logoPath, min(paint.hexColor))
            from PaintBrand brand
            left join Paint paint on paint.brand = brand
            where brand.id = :brandId
            group by brand.id, brand.name, brand.createdAt, brand.logoPath
            """)
    Optional<PaintBrandResponse> findCatalogBrandById(@Param("brandId") UUID brandId);
}
