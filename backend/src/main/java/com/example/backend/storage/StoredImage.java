package com.example.backend.storage;

public record StoredImage(
        String relativePath,
        String originalFilename,
        String contentType,
        long fileSize) {
}
