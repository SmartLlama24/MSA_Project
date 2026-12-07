package com.example.backend.auth.dto;

import java.time.Instant;

public record AuthResponse(
        String token,
        String accessToken,
        String refreshToken,
        long expiresIn,
        Instant accessTokenExpiresAt,
        AuthUserResponse user) {
}
