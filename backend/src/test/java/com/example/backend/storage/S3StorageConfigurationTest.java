package com.example.backend.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;

import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetUrlRequest;

class S3StorageConfigurationTest {

    private final S3StorageConfiguration configuration = new S3StorageConfiguration();

    @Test
    void configuresNeonRegionAndPathStyleAddressing() {
        S3Client client = configuration.s3Client(
                configuration.s3Configuration(),
                "https://br-polished-unit-bhlftzyg.storage.c-10.eu-central-1.aws.neon.tech",
                "eu-central-1",
                "test-access-key",
                "test-secret-key");
        try {
            assertEquals(Region.of("eu-central-1"), client.serviceClientConfiguration().region());
            assertEquals(
                    Boolean.TRUE,
                    configuration.s3Configuration().pathStyleAccessEnabled());
            assertEquals(
                    Boolean.FALSE,
                    configuration.s3Configuration().chunkedEncodingEnabled());
            assertTrue(client.utilities().getUrl(GetUrlRequest.builder()
                    .bucket("warpaint-media")
                    .key("sample.jpg")
                    .build())
                    .toString()
                    .contains("br-polished-unit-bhlftzyg.storage.c-10.eu-central-1.aws.neon.tech/warpaint-media/sample.jpg"));
        } finally {
            client.close();
        }
    }

    @Test
    void requiresCredentialsOnlyWhenNeonIsSelectedAndDoesNotEchoValues() {
        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> configuration.s3Client(
                        configuration.s3Configuration(),
                        "https://storage.example.neon.tech",
                        "eu-central-1",
                        "",
                        "do-not-print-this"));

        assertTrue(exception.getMessage().contains("NEON_S3_ACCESS_KEY_ID"));
        assertFalse(exception.getMessage().contains("do-not-print-this"));
    }

    @Test
    void rejectsNonHttpsEndpoint() {
        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> configuration.s3Client(
                        configuration.s3Configuration(),
                        "http://storage.example.neon.tech",
                        "eu-central-1",
                        "test-access-key",
                        "test-secret-key"));

        assertTrue(exception.getMessage().contains("NEON_S3_ENDPOINT"));
    }

    @Test
    void doesNotCreateAnS3ClientWhenFilesystemIsSelected() {
        AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        context.getEnvironment().getPropertySources().addFirst(new MapPropertySource(
                "test",
                Map.of("app.storage.provider", "filesystem")));
        context.register(S3StorageConfiguration.class);
        context.refresh();

        try {
            assertFalse(context.containsBean("s3Client"));
        } finally {
            context.close();
        }
    }
}
