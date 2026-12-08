package com.example.backend.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.backend.entity.Paint;

public interface PaintRepository extends JpaRepository<Paint, UUID> {

    @Query("""
            select paint
            from Paint paint
            join fetch paint.brand brand
            left join paint.paintRange paintRange
            where (:brandId is null or brand.id = :brandId)
              and (:rangeId is null or paint.paintRange.id = :rangeId)
              and (
                  lower(paint.name) like lower(concat('%', :search, '%'))
                  or lower(paint.paintType) like lower(concat('%', :search, '%'))
                  or lower(brand.name) like lower(concat('%', :search, '%'))
                  or lower(paintRange.name) like lower(concat('%', :search, '%'))
              )
            order by paint.name
            """)
    List<Paint> findCatalogPaints(
            @Param("brandId") UUID brandId,
            @Param("rangeId") UUID rangeId,
            @Param("search") String search);
}
