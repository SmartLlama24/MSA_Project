package com.example.backend.service;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.example.backend.auth.EmailAlreadyRegisteredException;
import com.example.backend.auth.InvalidCredentialsException;
import com.example.backend.auth.dto.AuthResponse;
import com.example.backend.auth.dto.AuthUserResponse;
import com.example.backend.auth.dto.LoginRequest;
import com.example.backend.auth.dto.RefreshTokenRequest;
import com.example.backend.auth.dto.RegisterRequest;
import com.example.backend.entity.AppUser;
import com.example.backend.repository.AppUserRepository;

@Service
public class AuthService {

    private final AppUserRepository appUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;

    public AuthService(
            AppUserRepository appUserRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            RefreshTokenService refreshTokenService) {
        this.appUserRepository = appUserRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Password must not exceed 72 UTF-8 bytes.");
        }
        if (appUserRepository.existsByEmail(email)) {
            throw new EmailAlreadyRegisteredException();
        }

        AppUser appUser = new AppUser(email, passwordEncoder.encode(request.password()));
        try {
            appUser = appUserRepository.saveAndFlush(appUser);
        } catch (DataIntegrityViolationException exception) {
            if (appUserRepository.existsByEmail(email)) {
                throw new EmailAlreadyRegisteredException(exception);
            }
            throw exception;
        }
        return createAuthResponse(appUser);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        String email = normalizeEmail(request.email());
        AppUser appUser = appUserRepository.findByEmail(email).orElse(null);
        if (appUser == null
                || request.password().getBytes(StandardCharsets.UTF_8).length > 72
                || !passwordEncoder.matches(request.password(), appUser.getPasswordHash())) {
            throw new InvalidCredentialsException();
        }
        return createAuthResponse(appUser);
    }

    @Transactional
    public Optional<AuthResponse> refresh(RefreshTokenRequest request) {
        Optional<RefreshTokenService.Rotation> rotation =
                refreshTokenService.rotate(request.refreshToken());
        return rotation.map(result -> createAuthResponse(result.user(), result.refreshToken()));
    }

    public void logout(RefreshTokenRequest request) {
        refreshTokenService.revoke(request.refreshToken());
    }

    private AuthResponse createAuthResponse(AppUser appUser) {
        return createAuthResponse(appUser, refreshTokenService.createToken(appUser));
    }

    private AuthResponse createAuthResponse(AppUser appUser, String refreshToken) {
        JwtService.IssuedToken accessToken = jwtService.generateAccessToken(appUser);
        AuthUserResponse user = new AuthUserResponse(appUser.getId(), appUser.getEmail(), appUser.getCreatedAt());
        return new AuthResponse(
                accessToken.token(),
                accessToken.token(),
                refreshToken,
                accessToken.expiresInSeconds(),
                accessToken.expiresAt(),
                user);
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
