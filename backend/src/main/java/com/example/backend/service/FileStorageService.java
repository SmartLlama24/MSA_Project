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
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import com.example.backend.storage.ImageStorage;
import com.example.backend.storage.ImageStorageSupport;
import com.example.backend.storage.StoredFile;
import com.example.backend.storage.StoredImage;

@Service
@ConditionalOnProperty(prefix = "app.storage", name = "provider", havingValue = "filesystem", matchIfMissing = true)
public class FileStorageService implements ImageStorage {

    public static final long MAX_IMAGE_SIZE = ImageStorageSupport.MAX_IMAGE_SIZE;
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

    @Override
    public StoredImage storeProjectImage(
            UUID userId,
            UUID projectId,
            UUID stepId,
            String imageType,
            byte[] bytes,
            String originalFilename) {
        Path relativePath = Path.of(ImageStorageSupport.projectImageKey(
                userId, projectId, stepId, imageType, bytes));
        return store(relativePath, bytes, originalFilename);
    }

    @Override
    public StoredImage storeObject(String relativePath, byte[] bytes, String originalFilename) {
        String key = ImageStorageSupport.validateRelativeKey(relativePath);
        return store(Path.of(key), bytes, originalFilename);
    }

    @Override
    public StoredImage storeSchemePreview(
            UUID userId,
            UUID schemeId,
            byte[] bytes,
            String originalFilename) {
        Path relativePath = Path.of(ImageStorageSupport.schemePreviewKey(userId, schemeId, bytes));
        return store(relativePath, bytes, originalFilename);
    }

    @Override
    public StoredFile loadBrandLogo(String filename) {
        String relativeKey = ImageStorageSupport.brandLogoKey(filename);
        Path path = root.resolve(relativeKey).normalize();
        if (!path.startsWith(brandLogoDirectory)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand logo not found");
        }
        return load(path, null);
    }

    @Override
    public StoredFile load(String relativePath, String contentType) {
        Path path = resolveRelativePath(relativePath);
        return load(path, contentType);
    }

    @Override
    public boolean exists(String relativePath) {
        Path path = resolveRelativePath(relativePath);
        try {
            ensureNoSymbolicLinks(path);
            return Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not check the stored image.", exception);
        }
    }

    @Override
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

    @Override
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
        StoredImage metadata = ImageStorageSupport.createStoredImage(
                toRelativeString(relativePath), bytes, originalFilename);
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
        return metadata;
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
                    ? ImageStorageSupport.detectContentType(readHeader(path))
                    : ImageStorageSupport.requireSupportedMediaType(contentType);
            return new StoredFile(
                    new FileSystemResource(path),
                    MediaType.parseMediaType(actualContentType),
                    size);
        } catch (IOException | IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Image file not found");
        }
    }

    private byte[] readHeader(Path path) throws IOException {
        try (InputStream input = Files.newInputStream(path)) {
            return input.readNBytes(12);
        }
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

    private static final class FileOperations {
        private final List<Path> pendingDeletes = new ArrayList<>();
        private final List<IOAction> rollbackActions = new ArrayList<>();
    }

    @FunctionalInterface
    private interface IOAction {
        void run() throws IOException;
    }
}
