package com.example.backend.storage;

import java.util.UUID;

public interface ImageStorage {

    StoredImage storeObject(String relativePath, byte[] bytes, String originalFilename);

    StoredImage storeProjectImage(
            UUID userId,
            UUID projectId,
            UUID stepId,
            String imageType,
            byte[] bytes,
            String originalFilename);

    StoredImage storeSchemePreview(
            UUID userId,
            UUID schemeId,
            byte[] bytes,
            String originalFilename);

    StoredFile loadBrandLogo(String filename);

    StoredFile load(String relativePath, String contentType);

    boolean exists(String relativePath);

    void move(String oldRelativePath, String newRelativePath);

    void deleteAfterCommit(String relativePath);
}
