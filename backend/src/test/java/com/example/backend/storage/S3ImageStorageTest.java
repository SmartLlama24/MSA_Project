package com.example.backend.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CopyObjectRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

class S3ImageStorageTest {

    private static final byte[] JPEG = {
            (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x00
    };

    private final S3Client s3Client = org.mockito.Mockito.mock(S3Client.class);
    private final S3ImageStorage storage = new S3ImageStorage(s3Client, "warpaint-media");

    @TempDir
    Path tempDirectory;

    @AfterEach
    void clearTransactionSynchronization() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void storesImagesWithTheExistingKeyLayoutAndContentType() {
        UUID userId = UUID.randomUUID();
        UUID projectId = UUID.randomUUID();

        StoredImage image = storage.storeProjectImage(
                userId, projectId, null, "cover", JPEG, "cover.jpg");

        assertTrue(image.relativePath().startsWith(
                "users/" + userId + "/projects/" + projectId + "/cover/"));
        assertTrue(image.relativePath().endsWith(".jpg"));
        assertEquals("image/jpeg", image.contentType());
        verify(s3Client).putObject(
                org.mockito.ArgumentMatchers.argThat((PutObjectRequest request) ->
                        request.bucket().equals("warpaint-media")
                                && request.key().equals(image.relativePath())
                                && request.contentType().equals("image/jpeg")
                                && request.contentLength() == JPEG.length),
                any(software.amazon.awssdk.core.sync.RequestBody.class));
    }

    @Test
    void streamsMigrationFileAndPreservesTheSource() throws IOException {
        Path source = tempDirectory.resolve("photo.jpg");
        Files.write(source, JPEG);
        when(s3Client.headObject(any(HeadObjectRequest.class)))
                .thenThrow(S3Exception.builder().statusCode(404).message("missing").build());

        storage.storeFile("existing/relative/photo.jpg", source, "image/jpeg");

        assertArrayEquals(JPEG, Files.readAllBytes(source));
        verify(s3Client).putObject(
                org.mockito.ArgumentMatchers.argThat((PutObjectRequest request) ->
                        request.bucket().equals("warpaint-media")
                                && request.key().equals("existing/relative/photo.jpg")
                                && request.contentType().equals("image/jpeg")
                                && request.contentLength() == JPEG.length),
                any(software.amazon.awssdk.core.sync.RequestBody.class));
    }

    @Test
    void refusesToOverwriteAnExistingMigrationObject() throws IOException {
        Path source = tempDirectory.resolve("photo.jpg");
        Files.write(source, JPEG);
        when(s3Client.headObject(any(HeadObjectRequest.class)))
                .thenReturn(HeadObjectResponse.builder().build());

        assertThrows(IllegalStateException.class,
                () -> storage.storeFile("existing/relative/photo.jpg", source, "image/jpeg"));

        verify(s3Client, never()).putObject(
                any(PutObjectRequest.class),
                any(software.amazon.awssdk.core.sync.RequestBody.class));
    }

    @Test
    void checksForObjectExistenceWithoutHidingOtherS3Errors() {
        when(s3Client.headObject(any(HeadObjectRequest.class)))
                .thenReturn(HeadObjectResponse.builder().build());
        assertTrue(storage.exists("users/user/projects/project/cover/photo.jpg"));

        when(s3Client.headObject(any(HeadObjectRequest.class)))
                .thenThrow(S3Exception.builder().statusCode(404).message("missing").build());
        assertFalse(storage.exists("users/user/projects/project/cover/missing.jpg"));
    }

    @Test
    void streamsPrivateObjectsWithTheirStoredContentType() throws Exception {
        when(s3Client.getObject(any(GetObjectRequest.class)))
                .thenReturn(new ResponseInputStream<>(
                        GetObjectResponse.builder()
                                .contentLength((long) JPEG.length)
                                .contentType("image/jpeg")
                                .build(),
                        new ByteArrayInputStream(JPEG)));

        StoredFile file = storage.load(
                "users/user/projects/project/cover/photo.jpg",
                null);

        assertEquals("image/jpeg", file.mediaType().toString());
        assertEquals(JPEG.length, file.size());
        assertArrayEquals(JPEG, file.resource().getInputStream().readAllBytes());
    }

    @Test
    void defersDeleteUntilCommitAndLeavesObjectsOnRollback() {
        when(s3Client.headObject(any(HeadObjectRequest.class)))
                .thenReturn(HeadObjectResponse.builder().build());
        TransactionSynchronizationManager.initSynchronization();

        storage.deleteAfterCommit("users/user/projects/project/cover/photo.jpg");
        verify(s3Client, never()).deleteObject(any(DeleteObjectRequest.class));

        TransactionSynchronizationManager.getSynchronizations()
                .forEach(sync -> sync.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));
        verify(s3Client, never()).deleteObject(any(DeleteObjectRequest.class));
    }

    @Test
    void movesByCopyingAndDeletesTheOldKeyOnlyAfterCommit() {
        TransactionSynchronizationManager.initSynchronization();
        when(s3Client.headObject(any(HeadObjectRequest.class))).thenAnswer(invocation -> {
            HeadObjectRequest request = invocation.getArgument(0);
            if (request.key().equals("old/path/photo.jpg")) {
                return HeadObjectResponse.builder().build();
            }
            throw S3Exception.builder().statusCode(404).message("missing").build();
        });

        storage.move("old/path/photo.jpg", "new/path/photo.jpg");
        verify(s3Client).copyObject(any(CopyObjectRequest.class));
        verify(s3Client, never()).deleteObject(any(DeleteObjectRequest.class));

        TransactionSynchronizationManager.getSynchronizations()
                .forEach(TransactionSynchronization::afterCommit);
        verify(s3Client).deleteObject(org.mockito.ArgumentMatchers.argThat(
                (DeleteObjectRequest request) -> request.key().equals("old/path/photo.jpg")));
    }

    @Test
    void rejectsTraversalKeysBeforeCallingS3() {
        assertThrows(ResponseStatusException.class, () -> storage.exists("../outside.jpg"));
        verify(s3Client, never()).headObject(any(HeadObjectRequest.class));
    }
}
