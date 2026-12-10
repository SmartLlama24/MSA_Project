package com.example.backend.storage;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public final class ImageStorageSupport {

    public static final long MAX_IMAGE_SIZE = 10L * 1024 * 1024;

    private ImageStorageSupport() {
    }

    public static String projectImageKey(
            UUID userId,
            UUID projectId,
            UUID stepId,
            String imageType,
            byte[] bytes) {
        String directory = switch (imageType) {
            case "cover", "reference" -> imageType;
            case "progress" -> {
                if (stepId == null) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "A step is required for progress photos");
                }
                yield "progress/" + stepId;
            }
            default -> throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unsupported project image type");
        };
        return "users/" + userId
                + "/projects/" + projectId
                + "/" + directory
                + "/" + randomImageFilename(bytes);
    }

    public static String schemePreviewKey(UUID userId, UUID schemeId, byte[] bytes) {
        return "users/" + userId
                + "/schemes/" + schemeId
                + "/preview/" + randomImageFilename(bytes);
    }

    public static String brandLogoKey(String filename) {
        if (filename == null
                || filename.isBlank()
                || filename.contains("/")
                || filename.contains("\\")
                || filename.equals(".")
                || filename.equals("..")
                || !filename.matches("[A-Za-z0-9._-]+")) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand logo not found");
        }
        return "brand-logos/" + filename;
    }

    public static String validateRelativeKey(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Image file not found");
        }
        String key = relativePath.replace('\\', '/');
        if (key.startsWith("/")
                || key.matches("^[A-Za-z]:.*")
                || key.endsWith("/")
                || key.contains("//")) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Image file not found");
        }
        for (String segment : key.split("/")) {
            if (segment.equals(".") || segment.equals("..")) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Image file not found");
            }
        }
        return key;
    }

    public static StoredImage createStoredImage(String key, byte[] bytes, String originalFilename) {
        String contentType = validateImage(bytes);
        return new StoredImage(
                validateRelativeKey(key),
                sanitizeOriginalFilename(originalFilename),
                contentType,
                bytes.length);
    }

    public static String detectContentType(byte[] header) {
        if (header.length >= 3
                && (header[0] & 0xFF) == 0xFF
                && (header[1] & 0xFF) == 0xD8
                && (header[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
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
            return "image/png";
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
            return "image/webp";
        }
        throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Only JPEG, PNG, and WebP images are supported");
    }

    public static String requireSupportedMediaType(String contentType) {
        return switch (contentType) {
            case "image/jpeg", "image/png", "image/webp" -> contentType;
            default -> throw new IllegalArgumentException("Unsupported stored image type");
        };
    }

    private static String validateImage(byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The image file is empty");
        }
        if (bytes.length > MAX_IMAGE_SIZE) {
            throw new ResponseStatusException(
                    HttpStatus.PAYLOAD_TOO_LARGE,
                    "Images must be 10 MB or smaller");
        }
        return detectContentType(bytes);
    }

    private static String randomImageFilename(byte[] bytes) {
        String contentType = detectContentType(bytes);
        return UUID.randomUUID() + "." + extensionFor(contentType);
    }

    private static String extensionFor(String contentType) {
        return switch (contentType) {
            case "image/jpeg" -> "jpg";
            case "image/png" -> "png";
            case "image/webp" -> "webp";
            default -> throw new IllegalArgumentException("Unsupported image type.");
        };
    }

    private static String sanitizeOriginalFilename(String filename) {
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
        return safeName.length() == 0 ? "image" : safeName.toString();
    }
}
