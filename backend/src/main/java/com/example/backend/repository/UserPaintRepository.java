package com.example.backend.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.example.backend.entity.UserPaint;
import com.example.backend.entity.UserPaintId;

public interface UserPaintRepository extends JpaRepository<UserPaint, UserPaintId> {

    @EntityGraph(attributePaths = "paint")
    List<UserPaint> findAllByUserIdOrderByUpdatedAtDesc(UUID userId);

    @EntityGraph(attributePaths = "paint")
    List<UserPaint> findAllByUserIdAndStatusOrderByUpdatedAtDesc(UUID userId, String status);

    @EntityGraph(attributePaths = "paint")
    Optional<UserPaint> findByUserIdAndPaintId(UUID userId, UUID paintId);
}
