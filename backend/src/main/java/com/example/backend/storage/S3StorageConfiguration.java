package com.example.backend.storage;

import java.net.URI;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "app.storage", name = "provider", havingValue = "neon")
public class S3StorageConfiguration {

    @Bean
    S3Configuration s3Configuration() {
        return S3Configuration.builder()
                .pathStyleAccessEnabled(true)
                .chunkedEncodingEnabled(false)
                .build();
    }

    @Bean
    S3Client s3Client(
            S3Configuration s3Configuration,
            @Value("${NEON_S3_ENDPOINT:}") String endpoint,
            @Value("${NEON_S3_REGION:}") String region,
            @Value("${NEON_S3_ACCESS_KEY_ID:}") String accessKeyId,
            @Value("${NEON_S3_SECRET_ACCESS_KEY:}") String secretAccessKey) {
        String requiredEndpoint = requireValue(endpoint, "NEON_S3_ENDPOINT");
        String requiredRegion = requireValue(region, "NEON_S3_REGION");
        String requiredAccessKeyId = requireValue(accessKeyId, "NEON_S3_ACCESS_KEY_ID");
        String requiredSecretAccessKey = requireValue(secretAccessKey, "NEON_S3_SECRET_ACCESS_KEY");
        URI endpointUri = parseEndpoint(requiredEndpoint);

        return S3Client.builder()
                .endpointOverride(endpointUri)
                .region(Region.of(requiredRegion))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(requiredAccessKeyId, requiredSecretAccessKey)))
                .serviceConfiguration(s3Configuration)
                .build();
    }

    static String requireValue(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(
                    name + " is required when app.storage.provider=neon.");
        }
        return value.trim();
    }

    private static URI parseEndpoint(String endpoint) {
        try {
            URI uri = URI.create(endpoint);
            if (!"https".equalsIgnoreCase(uri.getScheme())
                    || uri.getHost() == null
                    || uri.getUserInfo() != null
                    || uri.getQuery() != null
                    || uri.getFragment() != null
                    || (uri.getPath() != null
                            && !uri.getPath().isEmpty()
                            && !uri.getPath().equals("/"))) {
                throw new IllegalArgumentException();
            }
            return uri;
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException(
                    "NEON_S3_ENDPOINT must be an absolute HTTPS endpoint when app.storage.provider=neon.");
        }
    }
}
