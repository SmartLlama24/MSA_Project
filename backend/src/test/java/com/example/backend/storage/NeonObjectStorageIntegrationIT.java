package com.example.backend.storage;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.UUID;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;

@EnabledIfEnvironmentVariable(named = "NEON_STORAGE_INTEGRATION_TESTS", matches = "true")
class NeonObjectStorageIntegrationIT {

    private static final String TEST_PREFIX = "warpaint-integration-tests/";

    @Test
    void uploadsRetrievesAndDeletesAnIsolatedNeonObject() throws IOException {
        String bucket = requireEnvironmentVariable("NEON_S3_BUCKET");
        requireEnvironmentVariable("NEON_S3_ENDPOINT");
        requireEnvironmentVariable("NEON_S3_REGION");
        requireEnvironmentVariable("NEON_S3_ACCESS_KEY_ID");
        requireEnvironmentVariable("NEON_S3_SECRET_ACCESS_KEY");

        try (AnnotationConfigApplicationContext context = createNeonContext()) {
            S3Client s3Client = context.getBean(S3Client.class);
            ImageStorage imageStorage = context.getBean(ImageStorage.class);
            String key = unusedTestKey(imageStorage);
            byte[] imageBytes = createSmallPng();
            boolean objectMayExist = false;

            try {
                assertFalse(imageStorage.exists(key));
                objectMayExist = true;
                StoredImage uploaded = imageStorage.storeObject(key, imageBytes, "integration-test.png");
                assertEquals(key, uploaded.relativePath());

                StoredFile storedFile = imageStorage.load(key, null);
                assertEquals("image/png", storedFile.mediaType().toString());
                assertEquals(imageBytes.length, storedFile.size());
                try (InputStream input = storedFile.resource().getInputStream()) {
                    assertArrayEquals(imageBytes, input.readAllBytes());
                }

                deleteAfterCommit(imageStorage, key);
                assertFalse(imageStorage.exists(key));
            } finally {
                if (objectMayExist) {
                    s3Client.deleteObject(DeleteObjectRequest.builder()
                            .bucket(bucket)
                            .key(key)
                            .build());
                }
            }
        }
    }

    private static AnnotationConfigApplicationContext createNeonContext() {
        AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        context.getEnvironment().getPropertySources().addFirst(new MapPropertySource(
                "neon-integration-test",
                Map.of("app.storage.provider", "neon")));
        context.register(S3StorageConfiguration.class, S3ImageStorage.class);
        context.refresh();
        return context;
    }

    private static String unusedTestKey(ImageStorage imageStorage) {
        for (int attempt = 0; attempt < 5; attempt++) {
            String key = TEST_PREFIX + UUID.randomUUID() + ".png";
            if (!imageStorage.exists(key)) {
                return key;
            }
        }
        throw new IllegalStateException("Could not allocate an unused Neon integration-test object key.");
    }

    private static void deleteAfterCommit(ImageStorage imageStorage, String key) {
        TransactionSynchronizationManager.initSynchronization();
        try {
            imageStorage.deleteAfterCommit(key);
            for (TransactionSynchronization synchronization
                    : TransactionSynchronizationManager.getSynchronizations()) {
                synchronization.afterCommit();
            }
        } finally {
            if (TransactionSynchronizationManager.isSynchronizationActive()) {
                TransactionSynchronizationManager.clearSynchronization();
            }
        }
    }

    private static byte[] createSmallPng() throws IOException {
        BufferedImage image = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        if (!ImageIO.write(image, "png", output)) {
            throw new IllegalStateException("The JDK PNG encoder is unavailable.");
        }
        return output.toByteArray();
    }

    private static String requireEnvironmentVariable(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(name + " must be set to run the Neon integration test.");
        }
        return value;
    }
}
