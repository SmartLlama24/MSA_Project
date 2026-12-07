package com.example.backend.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.backend.entity.PaintingScheme;

public interface PaintingSchemeRepository extends JpaRepository<PaintingScheme, UUID> {

    List<PaintingScheme> findAllByUserIdOrderByUpdatedAtDesc(UUID userId);

    Optional<PaintingScheme> findByIdAndUserId(UUID schemeId, UUID userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select scheme from PaintingScheme scheme where scheme.id = :schemeId and scheme.userId = :userId")
    Optional<PaintingScheme> findOwnedByIdForUpdate(
            @Param("schemeId") UUID schemeId,
            @Param("userId") UUID userId);
}
