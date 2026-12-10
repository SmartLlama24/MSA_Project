package com.example.backend.storage.migration;

import com.example.backend.storage.S3ImageStorage;
import com.example.backend.storage.StoredFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ImageStorageMigrationTest {
    private static final byte[] PNG_HEADER = {
            (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0
    };

    @TempDir
    Path tempDirectory;

    @Test
    void uploadsWithOriginalRelativeKeyAndVerifiesHashes() throws Exception {
        Path root = createRoot();
        String key = "users/user-1/projects/project-1/cover/photo.png";
        Path source = writeImage(root, key, "image payload");
        byte[] sourceBytes = Files.readAllBytes(source);
        S3ImageStorage storage = mock(S3ImageStorage.class);
        when(storage.exists(key)).thenReturn(false);
        doNothing().when(storage).storeFile(key, source, "image/png");
        when(storage.loadForMigration(key)).thenReturn(storedFile(sourceBytes, "image/png"));

        ImageStorageMigration.MigrationSummary summary =
                migration(Optional.of(storage)).run(root, report("upload.csv"), false);

        assertEquals(1, summary.totalFilesDiscovered());
        assertEquals(1, summary.uploadedAndVerified());
        assertEquals(0, summary.failed());
        assertEquals(sourceBytes.length, summary.bytesTransferred());
        assertTrue(Files.readString(report("upload.csv")).contains("\"" + key + "\",\"" + key + "\""));
        assertTrue(Files.readString(report("upload.csv")).contains(sha256(sourceBytes)));
        assertTrue(Arrays.equals(sourceBytes, Files.readAllBytes(source)));
        verify(storage).storeFile(key, source, "image/png");
    }

    @Test
    void matchingExistingObjectIsNotUploadedAgain() throws Exception {
        Path root = createRoot();
        String key = "brand-logos/logo.png";
        byte[] bytes = imageBytes("same");
        writeImage(root, key, "same");
        S3ImageStorage storage = mock(S3ImageStorage.class);
        when(storage.exists(key)).thenReturn(true);
        when(storage.loadForMigration(key)).thenReturn(storedFile(bytes, "image/png"));

        ImageStorageMigration.MigrationSummary summary =
                migration(Optional.of(storage)).run(root, report("already.csv"), false);

        assertEquals(1, summary.alreadyExistsAndVerified());
        assertEquals(0, summary.uploadedAndVerified());
        verify(storage, times(0)).storeFile(anyString(), any(Path.class), anyString());
    }

    @Test
    void differingExistingObjectIsReportedAsConflict() throws Exception {
        Path root = createRoot();
        String key = "brand-logos/logo.png";
        writeImage(root, key, "source");
        S3ImageStorage storage = mock(S3ImageStorage.class);
        when(storage.exists(key)).thenReturn(true);
        when(storage.loadForMigration(key)).thenReturn(storedFile(imageBytes("different"), "image/png"));

        ImageStorageMigration.MigrationSummary summary =
                migration(Optional.of(storage)).run(root, report("conflict.csv"), false);

        assertEquals(1, summary.conflicts());
        assertEquals(0, summary.uploadedAndVerified());
        assertTrue(Files.readString(report("conflict.csv")).contains("CONFLICT"));
        verify(storage, times(0)).storeFile(anyString(), any(Path.class), anyString());
    }

    @Test
    void recordsUploadFailureAndContinuesWithOtherFiles() throws Exception {
        Path root = createRoot();
        Path first = writeImage(root, "a.png", "first");
        Path second = writeImage(root, "b.png", "second");
        S3ImageStorage storage = mock(S3ImageStorage.class);
        when(storage.exists(anyString())).thenReturn(false);
        doThrow(new IllegalStateException("simulated upload failure"))
                .when(storage).storeFile(eq("a.png"), eq(first), eq("image/png"));
        doNothing().when(storage).storeFile(eq("b.png"), eq(second), eq("image/png"));
        when(storage.loadForMigration("b.png"))
                .thenReturn(storedFile(Files.readAllBytes(second), "image/png"));

        ImageStorageMigration.MigrationSummary summary =
                migration(Optional.of(storage)).run(root, report("partial.csv"), false);

        assertEquals(2, summary.totalFilesDiscovered());
        assertEquals(1, summary.failed());
        assertEquals(1, summary.uploadedAndVerified());
        String csv = Files.readString(report("partial.csv"));
        assertTrue(csv.contains("simulated upload failure"));
        assertTrue(csv.contains("UPLOADED_AND_VERIFIED"));
    }

    @Test
    void dryRunReportsKeysWithoutUsingStorage() throws Exception {
        Path root = createRoot();
        String key = "users/user-1/schemes/scheme-1/preview/preview.png";
        writeImage(root, key, "dry run");

        ImageStorageMigration.MigrationSummary summary =
                migration(Optional.empty()).run(root, report("dry-run.csv"), true);

        assertEquals(1, summary.dryRun());
        assertEquals(0, summary.failed());
        assertTrue(Files.readString(report("dry-run.csv")).contains("\"" + key + "\",\"" + key + "\""));
    }

    @Test
    void repeatedRunRecognizesThePreviouslyUploadedObject() throws Exception {
        Path root = createRoot();
        String key = "brand-logos/logo.png";
        Path source = writeImage(root, key, "retry-safe");
        Map<String, byte[]> objects = new HashMap<>();
        S3ImageStorage storage = mock(S3ImageStorage.class);
        when(storage.exists(anyString())).thenAnswer(call -> objects.containsKey(call.getArgument(0)));
        doAnswer(call -> {
            objects.put(call.getArgument(0), Files.readAllBytes(call.getArgument(1)));
            return null;
        }).when(storage).storeFile(anyString(), any(Path.class), anyString());
        when(storage.loadForMigration(anyString())).thenAnswer(
                call -> storedFile(objects.get(call.getArgument(0)), "image/png"));

        ImageStorageMigration firstRun = migration(Optional.of(storage));
        ImageStorageMigration.MigrationSummary first =
                firstRun.run(root, report("first-run.csv"), false);
        ImageStorageMigration.MigrationSummary second =
                firstRun.run(root, report("second-run.csv"), false);

        assertEquals(1, first.uploadedAndVerified());
        assertEquals(1, second.alreadyExistsAndVerified());
        verify(storage, times(1)).storeFile(key, source, "image/png");
    }

    @Test
    void emptyStorageRootProducesAHeaderOnlyReport() throws Exception {
        Path root = createRoot();
        ImageStorageMigration.MigrationSummary summary =
                migration(Optional.empty()).run(root, report("empty.csv"), true);

        assertEquals(0, summary.totalFilesDiscovered());
        assertEquals(0, summary.dryRun());
        assertEquals(
                "source_relative_path,destination_object_key,file_size,source_sha256,"
                        + "destination_sha256,content_type,status,error",
                Files.readAllLines(report("empty.csv")).get(0));
    }

    @Test
    void unsupportedRegularFileIsReportedAsFailure() throws Exception {
        Path root = createRoot();
        Files.writeString(root.resolve("unknown.bin"), "not an image");

        ImageStorageMigration.MigrationSummary summary =
                migration(Optional.empty()).run(root, report("unsupported.csv"), true);

        assertEquals(1, summary.failed());
        assertTrue(Files.readString(report("unsupported.csv")).contains("Unsupported image signature"));
    }

    @Test
    void differentContentTypesDoNotCountAsMatchingObjects() throws Exception {
        Path root = createRoot();
        String key = "brand-logos/logo.png";
        writeImage(root, key, "same bytes");
        S3ImageStorage storage = mock(S3ImageStorage.class);
        when(storage.exists(key)).thenReturn(true);
        when(storage.loadForMigration(key)).thenReturn(storedFile(imageBytes("same bytes"), "image/jpeg"));

        ImageStorageMigration.MigrationSummary summary =
                migration(Optional.of(storage)).run(root, report("content-type.csv"), false);

        assertEquals(1, summary.conflicts());
        assertTrue(Files.readString(report("content-type.csv")).contains("CONFLICT"));
    }

    private ImageStorageMigration migration(Optional<S3ImageStorage> storage) {
        return new ImageStorageMigration(storage, ignored -> { });
    }

    private Path createRoot() throws IOException {
        Path root = tempDirectory.resolve("uploads");
        Files.createDirectories(root);
        return root;
    }

    private Path writeImage(Path root, String relativePath, String payload) throws IOException {
        Path file = root.resolve(relativePath);
        Files.createDirectories(file.getParent());
        Files.write(file, imageBytes(payload));
        return file;
    }

    private Path report(String name) {
        return tempDirectory.resolve(name);
    }

    private static byte[] imageBytes(String payload) {
        byte[] body = payload.getBytes(StandardCharsets.UTF_8);
        byte[] result = Arrays.copyOf(PNG_HEADER, PNG_HEADER.length + body.length);
        System.arraycopy(body, 0, result, PNG_HEADER.length, body.length);
        return result;
    }

    private static StoredFile storedFile(byte[] bytes, String contentType) {
        return new StoredFile(
                new ByteArrayResource(bytes),
                MediaType.parseMediaType(contentType),
                bytes.length);
    }

    private static String sha256(byte[] bytes) throws Exception {
        return java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }
}
