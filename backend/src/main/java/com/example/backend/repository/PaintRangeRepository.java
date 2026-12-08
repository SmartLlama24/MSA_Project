package com.example.backend.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.backend.entity.PaintRange;

public interface PaintRangeRepository extends JpaRepository<PaintRange, UUID> {

    List<PaintRange> findAllByBrand_IdOrderByNameAsc(UUID brandId);
}
