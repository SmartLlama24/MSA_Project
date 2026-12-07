package com.example.backend.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.backend.entity.AppUser;
import com.example.backend.entity.RefreshToken;
import com.example.backend.repository.RefreshTokenRepository;

@Service
public class RefreshTokenService {

    private static final int TOKEN_BYTES = 48;

    private final RefreshTokenRepository refreshTokenRepository;
    private final Clock clock;
    private final Duration expiration;
    private final SecureRandom secureRandom = new SecureRandom();

    public RefreshTokenService(
            RefreshTokenRepository refreshTokenRepository,
            Clock clock,
            @Value("${app.auth.refresh-token-expiration:P30D}") Duration expiration) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.clock = clock;
        this.expiration = expiration;
    }

    @Transactional
    public String createToken(AppUser user) {
        return createToken(user, UUID.randomUUID());
    }

    @Transactional
    public Optional<Rotation> rotate(String presentedToken) {
        Instant now = clock.instant();
        RefreshToken current = refreshTokenRepository
                .findByTokenHashForUpdate(hash(presentedToken))
                .orElse(null);
        if (current == null) {
            return Optional.empty();
        }

        if (current.isRevoked()) {
            revokeSession(current.getSessionId(), now);
            return Optional.empty();
        }
        if (!current.getExpiresAt().isAfter(now)) {
            current.revoke(now);
            return Optional.empty();
        }

        current.revoke(now);
        String nextToken = createToken(current.getUser(), current.getSessionId(), now);
        return Optional.of(new Rotation(current.getUser(), nextToken));
    }

    @Transactional
    public void revoke(String presentedToken) {
        Instant now = clock.instant();
        RefreshToken token = refreshTokenRepository
                .findByTokenHashForUpdate(hash(presentedToken))
                .orElse(null);
        if (token == null) {
            return;
        }

        if (token.isRevoked()) {
            revokeSession(token.getSessionId(), now);
            return;
        }
        token.revoke(now);
    }

    private String createToken(AppUser user, UUID sessionId) {
        return createToken(user, sessionId, clock.instant());
    }

    private String createToken(AppUser user, UUID sessionId, Instant createdAt) {
        byte[] randomBytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(randomBytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);

        refreshTokenRepository.save(new RefreshToken(
                user,
                sessionId,
                hash(rawToken),
                createdAt,
                createdAt.plus(expiration)));
        return rawToken;
    }

    private void revokeSession(UUID sessionId, Instant revokedAt) {
        List<RefreshToken> activeTokens = refreshTokenRepository
                .findAllBySessionIdAndRevokedFalse(sessionId);
        activeTokens.forEach(token -> token.revoke(revokedAt));
    }

    private String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available.", exception);
        }
    }

    public record Rotation(AppUser user, String refreshToken) {
    }
}
