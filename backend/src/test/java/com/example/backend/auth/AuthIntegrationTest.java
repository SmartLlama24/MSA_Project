package com.example.backend.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.Filter;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import com.example.backend.TestJwtProperties;
import com.example.backend.entity.RefreshToken;
import com.example.backend.repository.AppUserRepository;
import com.example.backend.repository.RefreshTokenRepository;
import com.example.backend.service.JwtService;

@SpringBootTest
@Transactional
class AuthIntegrationTest extends TestJwtProperties {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private FilterChainProxy springSecurityFilterChain;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private JwtEncoder jwtEncoder;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .addFilters((Filter) springSecurityFilterChain)
                .build();
    }

    @Test
    void registersUserWithBcryptHashAndReturnsJwtWithoutHash() throws Exception {
        String email = uniqueEmail();
        String password = "PaintbenchPass123";

        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(authJson(email, password)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.email").value(email))
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.expiresIn").value(900))
                .andExpect(jsonPath("$.accessTokenExpiresAt").isNotEmpty())
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.user.password_hash").doesNotExist())
                .andReturn();

        String body = result.getResponse().getContentAsString();
        String token = JsonPath.read(body, "$.token");
        String accessToken = JsonPath.read(body, "$.accessToken");
        String refreshToken = JsonPath.read(body, "$.refreshToken");
        UUID userId = UUID.fromString(JsonPath.read(body, "$.user.id"));
        var savedUser = appUserRepository.findByEmail(email).orElseThrow();
        var storedRefreshToken = refreshTokenRepository.findAll().stream()
                .filter(row -> row.getUser().getId().equals(userId))
                .findFirst()
                .orElseThrow();

        assertEquals(token, accessToken);
        assertNotEquals(refreshToken, storedRefreshToken.getTokenHash());
        assertEquals(sha256(refreshToken), storedRefreshToken.getTokenHash());
        assertEquals(
                Duration.ofDays(30),
                Duration.between(storedRefreshToken.getCreatedAt(), storedRefreshToken.getExpiresAt()));
        assertNotEquals(password, savedUser.getPasswordHash());
        assertTrue(passwordEncoder.matches(password, savedUser.getPasswordHash()));
        assertTrue(jwtService.isTokenValid(token));
        assertEquals(userId, jwtService.extractUserId(token));
        assertEquals(email, jwtService.extractEmail(token));
    }

    @Test
    void registrationWithExistingEmailReturnsConflict() throws Exception {
        String email = uniqueEmail();
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(authJson(email, "PaintbenchPass123")))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(authJson(email, "AnotherPass123")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Email is already registered."));
    }

    @Test
    void loginReturnsTokenAndUsesSameUnauthorizedMessageForInvalidCredentials() throws Exception {
        String email = uniqueEmail();
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(authJson(email, "PaintbenchPass123")))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(authJson(email, "PaintbenchPass123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.expiresIn").value(900))
                .andExpect(jsonPath("$.user.email").value(email));

        MvcResult wrongPassword = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(authJson(email, "WrongPassword123")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Invalid email or password."))
                .andReturn();

        MvcResult unknownEmail = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(authJson(uniqueEmail(), "WrongPassword123")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Invalid email or password."))
                .andReturn();

        assertEquals(
                wrongPassword.getResponse().getContentAsString(),
                unknownEmail.getResponse().getContentAsString());
    }

    @Test
    void refreshRotatesTokensAndReuseRevokesTheSession() throws Exception {
        String email = uniqueEmail();
        String oldRefreshToken = registerAndGetRefreshToken(email);

        MvcResult refreshResult = mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(refreshJson(oldRefreshToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.expiresIn").value(900))
                .andReturn();

        String response = refreshResult.getResponse().getContentAsString();
        String newRefreshToken = JsonPath.read(response, "$.refreshToken");
        assertNotEquals(oldRefreshToken, newRefreshToken);
        var oldStored = refreshTokenRepository.findAll().stream()
                .filter(row -> row.getTokenHash().equals(sha256(oldRefreshToken)))
                .findFirst()
                .orElseThrow();
        var storedRows = refreshTokenRepository.findAll().stream()
                .filter(row -> row.getSessionId().equals(oldStored.getSessionId()))
                .toList();
        assertEquals(2, storedRows.size());
        assertTrue(oldStored.isRevoked());
        assertFalse(storedRows.stream()
                .filter(row -> row.getTokenHash().equals(sha256(newRefreshToken)))
                .findFirst()
                .orElseThrow()
                .isRevoked());

        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(refreshJson(oldRefreshToken)))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(refreshJson(newRefreshToken)))
                .andExpect(status().isUnauthorized());
        assertTrue(refreshTokenRepository.findAll().stream()
                .filter(row -> row.getSessionId().equals(oldStored.getSessionId()))
                .allMatch(RefreshToken::isRevoked));
    }

    @Test
    void rejectsExpiredRefreshTokens() throws Exception {
        String email = uniqueEmail();
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(authJson(email, "PaintbenchPass123")))
                .andExpect(status().isCreated());
        var user = appUserRepository.findByEmail(email).orElseThrow();
        String expiredRawToken = "expired-test-token-" + UUID.randomUUID();
        Instant createdAt = Instant.now().minus(Duration.ofDays(31));
        refreshTokenRepository.saveAndFlush(new RefreshToken(
                user,
                UUID.randomUUID(),
                sha256(expiredRawToken),
                createdAt,
                createdAt.plus(Duration.ofDays(30))));

        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(refreshJson(expiredRawToken)))
                .andExpect(status().isUnauthorized());

        assertTrue(refreshTokenRepository.findAll().stream()
                .filter(row -> row.getTokenHash().equals(sha256(expiredRawToken)))
                .findFirst()
                .orElseThrow()
                .isRevoked());
    }

    @Test
    void logoutRevokesRefreshTokenAndSubsequentRefreshIsRejected() throws Exception {
        String refreshToken = registerAndGetRefreshToken(uniqueEmail());

        mockMvc.perform(post("/api/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(refreshJson(refreshToken)))
                .andExpect(status().isNoContent());

        assertTrue(refreshTokenRepository.findAll().stream()
                .filter(row -> row.getTokenHash().equals(sha256(refreshToken)))
                .findFirst()
                .orElseThrow()
                .isRevoked());
        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(refreshJson(refreshToken)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void publicPaintEndpointsAreAccessibleWithoutToken() throws Exception {
        mockMvc.perform(get("/api/paints")).andExpect(status().isOk());
        mockMvc.perform(get("/api/paint-brands")).andExpect(status().isOk());
    }

    @Test
    void rejectsMissingInvalidAndExpiredTokensOnProtectedPaths() throws Exception {
        mockMvc.perform(get("/api/user/me"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/user/me").header("Authorization", "Bearer invalid-token"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/user/me").header("Authorization", "Bearer " + expiredToken()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void returnsAuthenticatedUserWithoutSensitiveFields() throws Exception {
        String email = uniqueEmail();
        MvcResult registration = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(authJson(email, "PaintbenchPass123")))
                .andExpect(status().isCreated())
                .andReturn();

        String registrationBody = registration.getResponse().getContentAsString();
        String token = JsonPath.read(registrationBody, "$.token");
        String userId = JsonPath.read(registrationBody, "$.user.id");
        String createdAt = JsonPath.read(registrationBody, "$.user.createdAt");

        mockMvc.perform(get("/api/user/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(userId))
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.createdAt").value(createdAt))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.password_hash").doesNotExist());
    }

    @Test
    void returnsNotFoundWhenTokenReferencesMissingUser() throws Exception {
        UUID userId;
        do {
            userId = UUID.randomUUID();
        } while (appUserRepository.existsById(userId));

        mockMvc.perform(get("/api/user/me").header("Authorization", "Bearer " + tokenForUserId(userId)))
                .andExpect(status().isNotFound());
    }

    private String expiredToken() {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(UUID.randomUUID().toString())
                .issuedAt(now.minusSeconds(120))
                .expiresAt(now.minusSeconds(60))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    private String tokenForUserId(UUID userId) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("paintbench-backend")
                .subject(userId.toString())
                .issuedAt(now)
                .expiresAt(now.plusSeconds(60))
                .claim("email", "missing@example.com")
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    private String uniqueEmail() {
        return UUID.randomUUID() + "@example.com";
    }

    private String authJson(String email, String password) {
        return "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}";
    }

    private String registerAndGetRefreshToken(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(authJson(email, "PaintbenchPass123")))
                .andExpect(status().isCreated())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.refreshToken");
    }

    private String refreshJson(String refreshToken) {
        return "{\"refreshToken\":\"" + refreshToken + "\"}";
    }

    private String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
