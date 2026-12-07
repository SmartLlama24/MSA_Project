package com.example.backend.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.backend.entity.Project;

public interface ProjectRepository extends JpaRepository<Project, UUID> {

    List<Project> findAllByUserIdOrderByUpdatedAtDesc(UUID userId);

    Optional<Project> findByIdAndUserId(UUID projectId, UUID userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select project from Project project where project.id = :projectId and project.userId = :userId")
    Optional<Project> findOwnedByIdForUpdate(
            @Param("projectId") UUID projectId,
            @Param("userId") UUID userId);
}
