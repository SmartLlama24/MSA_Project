package com.example.backend.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import com.example.backend.storage.StoredFile;
import com.example.backend.storage.StoredImage;

@Service
public class FileStorageService {

    public static final long MAX_IMAGE_SIZE = 10L * 1024 * 1024;
    private static final Logger logger = LoggerFactory.getLogger(FileStorageService.class);

    private final Path root;
    private final Path brandLogoDirectory;
    private final Path pendingDeleteDirectory;

    public FileStorageService(@Value("${app.storage.root:uploads}") String storageRoot) {
        this.root = Path.of(storageRoot).toAbsolutePath().normalize();
        this.brandLogoDirectory = root.resolve("brand-logos");
        this.pendingDeleteDirectory = root.resolve(".pending-delete");
        try {
            Files.createDirectories(brandLogoDirectory);
            Files.createDirectories(pendingDeleteDirectory);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not initialize the image storage directory.", exception);
        }
    }

    public StoredImage storeProjectImage(
            UUID userId,
            UUID projectId,
            UUID stepId,
            String imageType,
            byte[] bytes,
            String originalFilename) {
        String directory = switch (imageType) {
            case "cover", "reference" -> imageType;
            case "progress" -> {
                if (stepId == null) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A step is required for progress photos");
                }
                yield "progress/" + stepId;
            }
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported project image type");
        };
        Path relativePath = Path.of(
                "users",
                userId.toString(),
                "projects",
                projectId.toString(),
                directory,
                randomImageFilename(bytes));
        return store(relativePath, bytes, originalFilename);
    }

    public StoredImage storeSchemePreview(
            UUID userId,
            UUID schemeId,
            byte[] bytes,
            String originalFilename) {
        Path relativePath = Path.of(
                "users",
                userId.toString(),
                "schemes",
                schemeId.toString(),
                "preview",
                randomImageFilename(bytes));
        return store(relativePath, bytes, originalFilename);
    }

    public StoredFile loadBrandLogo(String filename) {
        if (filename == null
                || filename.isBlank()
                || filename.contains("/")
                || filename.contains("\\")
                || filename.equals(".")
                || filename.equals("..")
                || !filename.matches("[A-Za-z0-9._-]+")) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand logo not found");
        }
        Path path = brandLogoDirectory.resolve(filename).normalize();
        if (!path.startsWith(brandLogoDirectory)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand logo not found");
        }
        return load(path, null);
    }

    public StoredFile load(String relativePath, String contentType) {
        Path path = resolveRelativePath(relativePath);
        return load(path, contentType);
    }

    public void move(String oldRelativePath, String newRelativePath) {
        Path oldPath = resolveRelativePath(oldRelativePath);
        Path newPath = resolveRelativePath(newRelativePath);
        if (oldPath.equals(newPath)) {
            return;
        }
        FileOperations operations = transactionFiles();
        try {
            ensureNoSymbolicLinks(oldPath);
            if (!Files.isRegularFile(oldPath, LinkOption.NOFOLLOW_LINKS)) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Image file not found");
            }
            createSafeDirectories(newPath.getParent());
            ensureNoSymbolicLinks(newPath);
            if (Files.exists(newPath, LinkOption.NOFOLLOW_LINKS)) {
                throw new IllegalStateException("The generated image destination already exists.");
            }
            moveFile(oldPath, newPath);
            operations.rollbackActions.add(() -> {
                createSafeDirectories(oldPath.getParent());
                moveFile(newPath, oldPath);
            });
        } catch (IOException exception) {
            throw new IllegalStateException("Could not move the stored image.", exception);
        }
    }

    public void deleteAfterCommit(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) {
            return;
        }
        Path source = resolveRelativePath(relativePath);
        if (!Files.exists(source, LinkOption.NOFOLLOW_LINKS)) {
            return;
        }
        Path staged = pendingDeleteDirectory.resolve(UUID.randomUUID().toString());
        FileOperations operations = transactionFiles();
        try {
            ensureNoSymbolicLinks(source);
            ensureNoSymbolicLinks(staged);
            if (!Files.isRegularFile(source, LinkOption.NOFOLLOW_LINKS)) {
                throw new IllegalStateException("The stored image is not a regular file.");
            }
            moveFile(source, staged);
            operations.pendingDeletes.add(staged);
            operations.rollbackActions.add(() -> {
                createSafeDirectories(source.getParent());
                moveFile(staged, source);
            });
        } catch (IOException exception) {
            throw new IllegalStateException("Could not stage the stored image for deletion.", exception);
        }
    }

    private StoredImage store(Path relativePath, byte[] bytes, String originalFilename) {
        ImageFormat format = validateImage(bytes);
        if (bytes.length > MAX_IMAGE_SIZE) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Images must be 10 MB or smaller");
        }
        Path destination = resolveRelativePath(relativePath.toString());
        Path temporaryFile = null;
        FileOperations operations = transactionFiles();
        try {
            createSafeDirectories(destination.getParent());
            ensureNoSymbolicLinks(destination);
            temporaryFile = Files.createTempFile(destination.getParent(), ".upload-", ".tmp");
            Files.write(temporaryFile, bytes);
            moveFile(temporaryFile, destination);
            operations.rollbackActions.add(() -> Files.deleteIfExists(destination));
        } catch (IOException exception) {
            if (temporaryFile != null) {
                try {
                    Files.deleteIfExists(temporaryFile);
                } catch (IOException cleanupException) {
                    exception.addSuppressed(cleanupException);
                }
            }
            throw new IllegalStateException("Could not store the uploaded image.", exception);
        }
        return new StoredImage(
                toRelativeString(relativePath),
                sanitizeOriginalFilename(originalFilename),
                format.contentType(),
                bytes.length);
    }

    private StoredFile load(Path path, String contentType) {
        try {
            ensureNoSymbolicLinks(path);
            if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Image file not found");
            }
            long size = Files.size(path);
            if (size > MAX_IMAGE_SIZE) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Image file not found");
            }
            String actualContentType = contentType == null
                    ? detectFormat(path).contentType()
                    : supportedMediaType(contentType);
            return new StoredFile(
                    new FileSystemResource(path),
                    MediaType.parseMediaType(actualContentType),
                    size);
        } catch (IOException | IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Image file not found");
        }
    }

    private ImageFormat validateImage(byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The image file is empty");
        }
        if (bytes.length > MAX_IMAGE_SIZE) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Images must be 10 MB or smaller");
        }
        return detectFormat(bytes);
    }

    private ImageFormat detectFormat(Path path) throws IOException {
        try (InputStream input = Files.newInputStream(path)) {
            return detectFormat(input.readNBytes(12));
        }
    }

    private ImageFormat detectFormat(byte[] header) {
        if (header.length >= 3
                && (header[0] & 0xFF) == 0xFF
                && (header[1] & 0xFF) == 0xD8
                && (header[2] & 0xFF) == 0xFF) {
            return new ImageFormat("image/jpeg", "jpg");
        }
        if (header.length >= 8
                && (header[0] & 0xFF) == 0x89
                && header[1] == 'P'
                && header[2] == 'N'
                && header[3] == 'G'
                && (header[4] & 0xFF) == 0x0D
                && (header[5] & 0xFF) == 0x0A
                && (header[6] & 0xFF) == 0x1A
                && (header[7] & 0xFF) == 0x0A) {
            return new ImageFormat("image/png", "png");
        }
        if (header.length >= 12
                && header[0] == 'R'
                && header[1] == 'I'
                && header[2] == 'F'
                && header[3] == 'F'
                && header[8] == 'W'
                && header[9] == 'E'
                && header[10] == 'B'
                && header[11] == 'P') {
            return new ImageFormat("image/webp", "webp");
        }
        throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Only JPEG, PNG, and WebP images are supported");
    }

    private String supportedMediaType(String contentType) {
        return switch (contentType) {
            case "image/jpeg", "image/png", "image/webp" -> contentType;
            default -> throw new IllegalArgumentException("Unsupported stored image type");
        };
    }

    private String randomImageFilename(byte[] bytes) {
        return UUID.randomUUID() + "." + detectFormat(bytes).extension();
    }

    private String sanitizeOriginalFilename(String filename) {
        if (filename == null || filename.isBlank()) {
            return "image";
        }
        String leafName = filename.replace('\\', '/');
        leafName = leafName.substring(leafName.lastIndexOf('/') + 1);
        StringBuilder safeName = new StringBuilder();
        for (int index = 0; index < leafName.length() && safeName.length() < 255; index++) {
            char character = leafName.charAt(index);
            if (!Character.isISOControl(character)) {
                safeName.append(character);
            }
        }
        return safeName.isEmpty() ? "image" : safeName.toString();
    }

    private Path resolveRelativePath(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Image file not found");
        }
        String portablePath = relativePath.replace('\\', '/');
        Path requested = Path.of(portablePath);
        if (requested.isAbsolute()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Image file not found");
        }
        Path resolved = root.resolve(requested).normalize();
        if (!resolved.startsWith(root) || resolved.equals(root)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Image file not found");
        }
        return resolved;
    }

    private void ensureNoSymbolicLinks(Path path) throws IOException {
        if (!path.normalize().startsWith(root)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Image file not found");
        }
        Path current = root;
        for (Path segment : root.relativize(path.normalize())) {
            current = current.resolve(segment);
            if (Files.isSymbolicLink(current)) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Image file not found");
            }
        }
    }

    private void createSafeDirectories(Path directory) throws IOException {
        Path normalized = directory.normalize();
        if (!normalized.startsWith(root)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Image file not found");
        }
        Path current = root;
        for (Path segment : root.relativize(normalized)) {
            current = current.resolve(segment);
            if (Files.isSymbolicLink(current)) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Image file not found");
            }
            if (!Files.exists(current, LinkOption.NOFOLLOW_LINKS)) {
                Files.createDirectory(current);
            } else if (!Files.isDirectory(current, LinkOption.NOFOLLOW_LINKS)) {
                throw new IllegalStateException("The image storage path is not a directory.");
            }
        }
    }

    private FileOperations transactionFiles() {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            throw new IllegalStateException("File changes require an active database transaction.");
        }
        if (TransactionSynchronizationManager.hasResource(this)) {
            return (FileOperations) TransactionSynchronizationManager.getResource(this);
        }

        FileOperations operations = new FileOperations();
        TransactionSynchronizationManager.bindResource(this, operations);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                try {
                    if (status == STATUS_COMMITTED) {
                        for (Path pendingDelete : operations.pendingDeletes) {
                            runSafely(() -> Files.deleteIfExists(pendingDelete),
                                    "Could not remove an image after its database record was deleted.");
                        }
                    } else {
                        List<IOAction> rollbackActions = new ArrayList<>(operations.rollbackActions);
                        Collections.reverse(rollbackActions);
                        for (IOAction action : rollbackActions) {
                            runSafely(action, "Could not restore an image after a failed database transaction.");
                        }
                    }
                } finally {
                    if (TransactionSynchronizationManager.hasResource(FileStorageService.this)) {
                        TransactionSynchronizationManager.unbindResource(FileStorageService.this);
                    }
                }
            }
        });
        return operations;
    }

    private void runSafely(IOAction action, String message) {
        try {
            action.run();
        } catch (IOException exception) {
            logger.error(message, exception);
        }
    }

    private void moveFile(Path source, Path destination) throws IOException {
        try {
            Files.move(source, destination, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException exception) {
            Files.move(source, destination);
        }
    }

    private String toRelativeString(Path path) {
        return root.relativize(resolveRelativePath(path.toString())).toString().replace('\\', '/');
    }

    private record ImageFormat(String contentType, String extension) {
    }

    private static final class FileOperations {
        private final List<Path> pendingDeletes = new ArrayList<>();
        private final List<IOAction> rollbackActions = new ArrayList<>();
    }

    @FunctionalInterface
    private interface IOAction {
        void run() throws IOException;
    }
}
