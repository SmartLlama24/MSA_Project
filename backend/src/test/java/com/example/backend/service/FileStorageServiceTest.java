package com.example.backend.service;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.example.backend.storage.StoredFile;

class FileStorageServiceTest {

    private static final byte[] JPEG_HEADER = {
            (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x00
    };

    @TempDir
    Path temporaryDirectory;

    private FileStorageService fileStorageService;

    @BeforeEach
    void setUp() {
        fileStorageService = new FileStorageService(temporaryDirectory.toString());
    }

    @Test
    void servesLogoFromBrandLogoDirectoryAndRejectsTraversal() throws IOException {
        Path logoDirectory = temporaryDirectory.resolve("brand-logos");
        Files.write(logoDirectory.resolve("citadel.jpg"), JPEG_HEADER);

        StoredFile logo = fileStorageService.loadBrandLogo("citadel.jpg");
        assertEquals("image/jpeg", logo.mediaType().toString());
        assertArrayEquals(JPEG_HEADER, logo.resource().getInputStream().readAllBytes());

        assertThrows(
                ResponseStatusException.class,
                () -> fileStorageService.loadBrandLogo("..\\outside.jpg"));
    }

    @Test
    void rejectsUnsupportedImageSignaturesAndOversizedImages() {
        ResponseStatusException unsupported = assertThrows(
                ResponseStatusException.class,
                () -> fileStorageService.storeProjectImage(
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        null,
                        "reference",
                        "not an image".getBytes(java.nio.charset.StandardCharsets.UTF_8),
                        "image.png"));
        assertEquals(HttpStatus.BAD_REQUEST, unsupported.getStatusCode());

        byte[] oversized = new byte[(int) FileStorageService.MAX_IMAGE_SIZE + 1];
        System.arraycopy(JPEG_HEADER, 0, oversized, 0, JPEG_HEADER.length);
        ResponseStatusException tooLarge = assertThrows(
                ResponseStatusException.class,
                () -> fileStorageService.storeProjectImage(
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        null,
                        "reference",
                        oversized,
                        "large.jpg"));
        assertEquals(HttpStatus.PAYLOAD_TOO_LARGE, tooLarge.getStatusCode());
    }
}
