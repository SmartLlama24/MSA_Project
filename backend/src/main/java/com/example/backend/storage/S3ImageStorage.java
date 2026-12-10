package com.example.backend.storage;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.SequenceInputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CopyObjectRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

@Service
@ConditionalOnProperty(prefix = "app.storage", name = "provider", havingValue = "neon")
public class S3ImageStorage implements ImageStorage {

    private static final Logger logger = LoggerFactory.getLogger(S3ImageStorage.class);

    private final S3Client s3Client;
    private final String bucket;

    public S3ImageStorage(
            S3Client s3Client,
            @Value("${NEON_S3_BUCKET:}") String bucket) {
        if (bucket == null || bucket.isBlank()) {
            throw new IllegalStateException(
                    "NEON_S3_BUCKET is required when app.storage.provider=neon.");
        }
        this.s3Client = s3Client;
        this.bucket = bucket.trim();
    }

    @Override
    public StoredImage storeProjectImage(
            UUID userId,
            UUID projectId,
            UUID stepId,
            String imageType,
            byte[] bytes,
            String originalFilename) {
        String key = ImageStorageSupport.projectImageKey(
                userId, projectId, stepId, imageType, bytes);
        return storeObject(key, bytes, originalFilename);
    }

    @Override
    public StoredImage storeSchemePreview(
            UUID userId,
            UUID schemeId,
            byte[] bytes,
            String originalFilename) {
        String key = ImageStorageSupport.schemePreviewKey(userId, schemeId, bytes);
        return storeObject(key, bytes, originalFilename);
    }

    @Override
    public StoredFile loadBrandLogo(String filename) {
        return load(ImageStorageSupport.brandLogoKey(filename), null);
    }

    @Override
    public StoredFile load(String relativePath, String contentType) {
        return load(relativePath, contentType, ImageStorageSupport.MAX_IMAGE_SIZE);
    }

    public StoredFile loadForMigration(String relativePath) {
        return load(relativePath, null, Long.MAX_VALUE);
    }

    private StoredFile load(String relativePath, String contentType, long maxSize) {
        String key = ImageStorageSupport.validateRelativeKey(relativePath);
        ResponseInputStream<GetObjectResponse> response;
        try {
            response = s3Client.getObject(GetObjectRequest.builder()
                    .bucket(bucket)
                    .key(key)
                    .build());
        } catch (S3Exception exception) {
            if (isNotFound(exception)) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Image file not found");
            }
            throw new IllegalStateException("Could not read the image from object storage.", exception);
        }

        try {
            Long contentLength = response.response().contentLength();
            if (contentLength == null || contentLength < 0
                    || contentLength > maxSize) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Image file not found");
            }

            byte[] header = response.readNBytes(12);
            String responseContentType = response.response().contentType();
            String actualContentType = contentType != null
                    ? ImageStorageSupport.requireSupportedMediaType(contentType)
                    : responseContentType != null
                            ? ImageStorageSupport.requireSupportedMediaType(responseContentType)
                            : ImageStorageSupport.detectContentType(header);
            InputStream body = new SequenceInputStream(new ByteArrayInputStream(header), response);
            return new StoredFile(
                    new InputStreamResource(body),
                    MediaType.parseMediaType(actualContentType),
                    contentLength);
        } catch (IOException | IllegalArgumentException exception) {
            closeAfterFailure(response, exception);
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Image file not found");
        } catch (ResponseStatusException exception) {
            closeAfterFailure(response, exception);
            throw exception;
        }
    }

    @Override
    public boolean exists(String relativePath) {
        String key = ImageStorageSupport.validateRelativeKey(relativePath);
        try {
            s3Client.headObject(HeadObjectRequest.builder()
                    .bucket(bucket)
                    .key(key)
                    .build());
            return true;
        } catch (S3Exception exception) {
            if (isNotFound(exception)) {
                return false;
            }
            throw new IllegalStateException("Could not check the image in object storage.", exception);
        }
    }

    @Override
    public void move(String oldRelativePath, String newRelativePath) {
        String oldKey = ImageStorageSupport.validateRelativeKey(oldRelativePath);
        String newKey = ImageStorageSupport.validateRelativeKey(newRelativePath);
        if (oldKey.equals(newKey)) {
            return;
        }
        requireActiveTransaction();
        if (!exists(oldKey)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Image file not found");
        }
        if (exists(newKey)) {
            throw new IllegalStateException("The generated image destination already exists.");
        }

        try {
            s3Client.copyObject(CopyObjectRequest.builder()
                    .sourceBucket(bucket)
                    .sourceKey(oldKey)
                    .destinationBucket(bucket)
                    .destinationKey(newKey)
                    .build());
        } catch (SdkException exception) {
            throw new IllegalStateException("Could not copy the stored image in object storage.", exception);
        }
        registerAfterCommitDelete(oldKey);
    }

    @Override
    public void deleteAfterCommit(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) {
            return;
        }
        String key = ImageStorageSupport.validateRelativeKey(relativePath);
        if (!exists(key)) {
            return;
        }
        requireActiveTransaction();
        registerAfterCommitDelete(key);
    }

    @Override
    public StoredImage storeObject(String relativePath, byte[] bytes, String originalFilename) {
        String key = ImageStorageSupport.validateRelativeKey(relativePath);
        StoredImage image = ImageStorageSupport.createStoredImage(key, bytes, originalFilename);
        try {
            s3Client.putObject(
                    PutObjectRequest.builder()
                            .bucket(bucket)
                            .key(image.relativePath())
                            .contentType(image.contentType())
                            .contentLength(image.fileSize())
                            .build(),
                    RequestBody.fromBytes(bytes));
        } catch (SdkException exception) {
            throw new IllegalStateException("Could not store the uploaded image in object storage.", exception);
        }
        return image;
    }

    public void storeFile(String relativePath, Path sourceFile, String contentType) throws IOException {
        String key = ImageStorageSupport.validateRelativeKey(relativePath);
        if (!Files.isRegularFile(sourceFile, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Migration source must be a regular file.");
        }

        String supportedContentType = ImageStorageSupport.requireSupportedMediaType(contentType);
        String detectedContentType;
        try (InputStream input = Files.newInputStream(sourceFile)) {
            detectedContentType = ImageStorageSupport.detectContentType(input.readNBytes(12));
        }
        if (!supportedContentType.equals(detectedContentType)) {
            throw new IOException("Migration source content type does not match its image signature.");
        }

        long contentLength = Files.size(sourceFile);
        if (exists(key)) {
            throw new IllegalStateException("The destination object already exists.");
        }
        try {
            s3Client.putObject(
                    PutObjectRequest.builder()
                            .bucket(bucket)
                            .key(key)
                            .contentType(supportedContentType)
                            .contentLength(contentLength)
                            .build(),
                    RequestBody.fromFile(sourceFile));
        } catch (SdkException exception) {
            throw new IllegalStateException("Could not stream the migration file to object storage.", exception);
        }
    }

    private void registerAfterCommitDelete(String key) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    s3Client.deleteObject(DeleteObjectRequest.builder()
                            .bucket(bucket)
                            .key(key)
                            .build());
                } catch (SdkException exception) {
                    logger.error(
                            "Could not remove a replaced image from object storage after the database transaction committed ({}).",
                            exception.getClass().getSimpleName());
                }
            }
        });
    }

    private static boolean isNotFound(S3Exception exception) {
        return exception.statusCode() == HttpStatus.NOT_FOUND.value();
    }

    private static void requireActiveTransaction() {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            throw new IllegalStateException("Object storage changes require an active database transaction.");
        }
    }

    private static void closeAfterFailure(InputStream input, Exception originalException) {
        try {
            input.close();
        } catch (IOException closeException) {
            originalException.addSuppressed(closeException);
        }
    }
}
