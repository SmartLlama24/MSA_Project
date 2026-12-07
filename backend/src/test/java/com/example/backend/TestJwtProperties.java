package com.example.backend;

import java.security.SecureRandom;
import java.util.Base64;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

public abstract class TestJwtProperties {

    private static final String GENERATED_TEST_SECRET = generateTestSecret();

    @DynamicPropertySource
    protected static void jwtProperties(DynamicPropertyRegistry registry) {
        registry.add("JWT_SECRET_BASE64", () -> GENERATED_TEST_SECRET);
    }

    private static String generateTestSecret() {
        byte[] secret = new byte[32];
        new SecureRandom().nextBytes(secret);
        return Base64.getEncoder().encodeToString(secret);
    }
}
