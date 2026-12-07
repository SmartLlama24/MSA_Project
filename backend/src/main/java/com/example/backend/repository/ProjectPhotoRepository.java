package com.example.backend.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.backend.entity.ProjectPhoto;

public interface ProjectPhotoRepository extends JpaRepository<ProjectPhoto, UUID> {

    List<ProjectPhoto> findAllByProject_IdOrderByCreatedAtAsc(UUID projectId);

    List<ProjectPhoto> findAllByProject_IdAndProjectStepIdOrderByCreatedAtAsc(
            UUID projectId,
            UUID projectStepId);

    Optional<ProjectPhoto> findByIdAndProject_Id(UUID photoId, UUID projectId);
}
