package com.example.backend.storage.migration;

import com.example.backend.storage.ImageStorageSupport;
import com.example.backend.storage.S3ImageStorage;
import com.example.backend.storage.StoredFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Stream;

public final class ImageStorageMigration {
    private static final int PROGRESS_INTERVAL = 25;
    private static final int HASH_BUFFER_SIZE = 64 * 1024;
    private static final String CSV_HEADER =
            "source_relative_path,destination_object_key,file_size,source_sha256,"
                    + "destination_sha256,content_type,status,error";

    private final Optional<S3ImageStorage> destination;
    private final Consumer<String> progress;

    public ImageStorageMigration(Optional<S3ImageStorage> destination, Consumer<String> progress) {
        this.destination = destination;
        this.progress = progress;
    }

    public MigrationSummary run(Path sourceDirectory, Path reportPath, boolean dryRun) throws IOException {
        Path sourceRoot = sourceDirectory.toAbsolutePath().normalize();
        if (!Files.isDirectory(sourceRoot, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("The source storage root must be an existing directory.");
        }

        Path absoluteReport = reportPath.toAbsolutePath().normalize();
        if (absoluteReport.startsWith(sourceRoot)) {
            throw new IOException("The CSV report must be outside the source storage directory.");
        }
        if (Files.exists(absoluteReport, LinkOption.NOFOLLOW_LINKS)) {
            throw new FileAlreadyExistsException(absoluteReport.toString());
        }
        if (!dryRun && destination.isEmpty()) {
            throw new IllegalStateException("Neon storage is required unless --dry-run is selected.");
        }

        List<Path> files;
        try (Stream<Path> paths = Files.walk(sourceRoot)) {
            files = paths
                    .filter(path -> !path.equals(sourceRoot))
                    .filter(path -> Files.isSymbolicLink(path)
                            || !Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS))
                    .sorted(Comparator.comparing(path -> sourceKey(sourceRoot, path)))
                    .toList();
        }

        Path reportParent = absoluteReport.getParent();
        if (reportParent != null) {
            Files.createDirectories(reportParent);
        }

        Counters counters = new Counters();
        try (BufferedWriter writer = Files.newBufferedWriter(
                absoluteReport,
                java.nio.charset.StandardCharsets.UTF_8,
                StandardOpenOption.CREATE_NEW,
                StandardOpenOption.WRITE)) {
            writer.write(CSV_HEADER);
            writer.newLine();
            writer.flush();

            for (int index = 0; index < files.size(); index++) {
                MigrationRecord record = migrateOne(sourceRoot, files.get(index), dryRun);
                writeRecord(writer, record);
                writer.flush();
                counters.add(record);

                int completed = index + 1;
                if (completed % PROGRESS_INTERVAL == 0 || completed == files.size()) {
                    progress.accept("Processed " + completed + " of " + files.size() + " discovered files.");
                }
            }
        }

        return counters.toSummary(files.size());
    }

    private MigrationRecord migrateOne(Path root, Path file, boolean dryRun) {
        String key = sourceKey(root, file);
        Long fileSize = null;
        String sourceHash = "";
        String destinationHash = "";
        String contentType = "";
        long bytesTransferred = 0;

        if (Files.isSymbolicLink(file)) {
            return record(key, fileSize, sourceHash, destinationHash, contentType,
                    MigrationStatus.SKIPPED, "Symbolic links are not followed or migrated.", bytesTransferred);
        }

        if (isInternalStagingFile(root, file)) {
            try {
                fileSize = Files.size(file);
            } catch (IOException exception) {
                return record(key, fileSize, sourceHash, destinationHash, contentType,
                        MigrationStatus.SKIPPED,
                        "Internal upload or pending-delete file; size unavailable: " + safeError(exception),
                        bytesTransferred);
            }
            return record(key, fileSize, sourceHash, destinationHash, contentType,
                    MigrationStatus.SKIPPED, "Internal upload or pending-delete file.", bytesTransferred);
        }

        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
            return record(key, fileSize, sourceHash, destinationHash, contentType,
                    MigrationStatus.SKIPPED, "Entry is not a regular file.", bytesTransferred);
        }

        try {
            SourceFingerprint source = fingerprint(file);
            fileSize = source.size();
            sourceHash = source.sha256();
            try {
                contentType = detectContentType(file);
            } catch (ResponseStatusException exception) {
                return record(key, fileSize, sourceHash, destinationHash, contentType,
                        MigrationStatus.FAILED,
                        "Unsupported image signature; only JPEG, PNG, and WebP files can be migrated.",
                        bytesTransferred);
            }

            if (dryRun) {
                return record(key, fileSize, sourceHash, destinationHash, contentType,
                        MigrationStatus.DRY_RUN, "", bytesTransferred);
            }

            S3ImageStorage storage = destination.orElseThrow();
            if (storage.exists(key)) {
                StoredFingerprint existing = fingerprint(storage.loadForMigration(key));
                destinationHash = existing.sha256();
                if (matches(source, contentType, existing)) {
                    return record(key, fileSize, sourceHash, destinationHash, contentType,
                            MigrationStatus.ALREADY_EXISTS_AND_VERIFIED, "", bytesTransferred);
                }
                return record(key, fileSize, sourceHash, destinationHash, contentType,
                        MigrationStatus.CONFLICT, "Existing destination object differs from the source.", bytesTransferred);
            }

            storage.storeFile(key, file, contentType);
            bytesTransferred = source.size();

            SourceFingerprint afterUpload = fingerprint(file);
            StoredFingerprint uploaded = fingerprint(storage.loadForMigration(key));
            destinationHash = uploaded.sha256();
            if (!source.equals(afterUpload)) {
                return record(key, fileSize, sourceHash, destinationHash, contentType,
                        MigrationStatus.FAILED, "Source file changed during transfer.", bytesTransferred);
            }
            if (matches(source, contentType, uploaded)) {
                return record(key, fileSize, sourceHash, destinationHash, contentType,
                        MigrationStatus.UPLOADED_AND_VERIFIED, "", bytesTransferred);
            }
            return record(key, fileSize, sourceHash, destinationHash, contentType,
                    MigrationStatus.FAILED, "Uploaded object failed size, SHA-256, or content-type verification.",
                    bytesTransferred);
        } catch (IOException | RuntimeException exception) {
            return record(key, fileSize, sourceHash, destinationHash, contentType,
                    MigrationStatus.FAILED, safeError(exception), bytesTransferred);
        }
    }

    private static boolean matches(
            SourceFingerprint source,
            String sourceContentType,
            StoredFingerprint destination) {
        return source.size() == destination.size()
                && source.sha256().equals(destination.sha256())
                && sourceContentType.equals(destination.contentType());
    }

    private static SourceFingerprint fingerprint(Path file) throws IOException {
        try (InputStream input = Files.newInputStream(file)) {
            return fingerprint(input);
        }
    }

    private static StoredFingerprint fingerprint(StoredFile storedFile) throws IOException {
        try (InputStream input = storedFile.resource().getInputStream()) {
            SourceFingerprint fingerprint = fingerprint(input);
            return new StoredFingerprint(
                    fingerprint.size(),
                    fingerprint.sha256(),
                    storedFile.mediaType().toString());
        }
    }

    private static SourceFingerprint fingerprint(InputStream input) throws IOException {
        MessageDigest digest = newSha256();
        byte[] buffer = new byte[HASH_BUFFER_SIZE];
        long size = 0;
        int read;
        while ((read = input.read(buffer)) != -1) {
            digest.update(buffer, 0, read);
            size += read;
        }
        return new SourceFingerprint(size, HexFormat.of().formatHex(digest.digest()));
    }

    private static String detectContentType(Path file) throws IOException {
        try (InputStream input = Files.newInputStream(file)) {
            return ImageStorageSupport.detectContentType(input.readNBytes(12));
        }
    }

    private static MessageDigest newSha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available in this Java runtime.", exception);
        }
    }

    private static boolean isInternalStagingFile(Path root, Path file) {
        Path relative = root.relativize(file);
        if (relative.getNameCount() > 0 && relative.getName(0).toString().equals(".pending-delete")) {
            return true;
        }
        String filename = file.getFileName().toString();
        return filename.startsWith(".upload-") || filename.endsWith(".tmp");
    }

    private static String sourceKey(Path root, Path path) {
        return root.relativize(path).toString().replace('\\', '/');
    }

    private static MigrationRecord record(
            String key,
            Long fileSize,
            String sourceHash,
            String destinationHash,
            String contentType,
            MigrationStatus status,
            String error,
            long bytesTransferred) {
        return new MigrationRecord(
                key, key, fileSize, sourceHash, destinationHash, contentType, status, error, bytesTransferred);
    }

    private static String safeError(Exception exception) {
        String message = exception.getMessage() == null ? "" : exception.getMessage();
        for (String variable : List.of("NEON_S3_ACCESS_KEY_ID", "NEON_S3_SECRET_ACCESS_KEY")) {
            String secret = System.getenv(variable);
            if (secret != null && !secret.isBlank()) {
                message = message.replace(secret, "[REDACTED]");
            }
        }
        String detail = exception.getClass().getSimpleName();
        return message.isBlank() ? detail : detail + ": " + message;
    }

    private static void writeRecord(BufferedWriter writer, MigrationRecord record) throws IOException {
        List<String> fields = new ArrayList<>();
        fields.add(record.sourceRelativePath());
        fields.add(record.destinationObjectKey());
        fields.add(record.fileSize() == null ? "" : record.fileSize().toString());
        fields.add(record.sourceSha256());
        fields.add(record.destinationSha256());
        fields.add(record.contentType());
        fields.add(record.status().name());
        fields.add(record.error());
        writer.write(fields.stream().map(ImageStorageMigration::csv).reduce((a, b) -> a + "," + b).orElse(""));
        writer.newLine();
    }

    private static String csv(String value) {
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    public enum MigrationStatus {
        UPLOADED_AND_VERIFIED,
        ALREADY_EXISTS_AND_VERIFIED,
        DRY_RUN,
        FAILED,
        CONFLICT,
        SKIPPED
    }

    public record MigrationRecord(
            String sourceRelativePath,
            String destinationObjectKey,
            Long fileSize,
            String sourceSha256,
            String destinationSha256,
            String contentType,
            MigrationStatus status,
            String error,
            long bytesTransferred) {
    }

    public record MigrationSummary(
            int totalFilesDiscovered,
            int uploadedAndVerified,
            int alreadyExistsAndVerified,
            int dryRun,
            int failed,
            int conflicts,
            int skipped,
            long bytesTransferred) {
        public boolean hasFailuresOrConflicts() {
            return failed > 0 || conflicts > 0;
        }
    }

    private record SourceFingerprint(long size, String sha256) {
    }

    private record StoredFingerprint(long size, String sha256, String contentType) {
    }

    private static final class Counters {
        private int uploadedAndVerified;
        private int alreadyExistsAndVerified;
        private int dryRun;
        private int failed;
        private int conflicts;
        private int skipped;
        private long bytesTransferred;

        private void add(MigrationRecord record) {
            switch (record.status()) {
                case UPLOADED_AND_VERIFIED -> uploadedAndVerified++;
                case ALREADY_EXISTS_AND_VERIFIED -> alreadyExistsAndVerified++;
                case DRY_RUN -> dryRun++;
                case FAILED -> failed++;
                case CONFLICT -> conflicts++;
                case SKIPPED -> skipped++;
            }
            bytesTransferred += record.bytesTransferred();
        }

        private MigrationSummary toSummary(int totalFilesDiscovered) {
            return new MigrationSummary(
                    totalFilesDiscovered,
                    uploadedAndVerified,
                    alreadyExistsAndVerified,
                    dryRun,
                    failed,
                    conflicts,
                    skipped,
                    bytesTransferred);
        }
    }
}
