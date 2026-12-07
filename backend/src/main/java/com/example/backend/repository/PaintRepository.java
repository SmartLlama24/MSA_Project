package com.example.backend.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.backend.entity.Paint;

public interface PaintRepository extends JpaRepository<Paint, UUID> {

    List<Paint> findAllByOrderByNameAsc();

    List<Paint> findAllByBrand_IdOrderByNameAsc(UUID brandId);

    @Query("""
            select paint
            from Paint paint
            join fetch paint.brand brand
            where lower(paint.name) like lower(concat('%', :search, '%'))
               or lower(paint.paintType) like lower(concat('%', :search, '%'))
               or lower(brand.name) like lower(concat('%', :search, '%'))
            order by paint.name
            """)
    List<Paint> searchCatalogPaints(@Param("search") String search);

    @Query("""
            select paint
            from Paint paint
            join fetch paint.brand brand
            where brand.id = :brandId
              and (
                  lower(paint.name) like lower(concat('%', :search, '%'))
                  or lower(paint.paintType) like lower(concat('%', :search, '%'))
                  or lower(brand.name) like lower(concat('%', :search, '%'))
              )
            order by paint.name
            """)
    List<Paint> searchCatalogPaintsByBrand(
            @Param("brandId") UUID brandId,
            @Param("search") String search);
}
