package com.mss.shopsphere_backend.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.Base64;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.mss.shopsphere_backend.auth.config.JwtProperties;
import com.mss.shopsphere_backend.auth.entity.RefreshToken;
import com.mss.shopsphere_backend.auth.repository.RefreshTokenRepository;
import com.mss.shopsphere_backend.auth.security.JwtService;
import com.mss.shopsphere_backend.cart.repository.CartRepository;
import com.mss.shopsphere_backend.user.entity.User;
import com.mss.shopsphere_backend.user.entity.UserRole;
import com.mss.shopsphere_backend.user.repository.UserRepository;

import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class JwtAuthenticationIntegrationTest {

    private static final String TEST_EMAIL = "jwt-user@shopsphere.test";
    private static final String TEST_PASSWORD = "JwtUser@Strong1";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private CartRepository cartRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User testUser;

    @BeforeEach
    void setUp() {
        refreshTokenRepository.deleteAll();
        cartRepository.deleteAll();
        userRepository.findByEmailIgnoreCase(TEST_EMAIL).ifPresent(userRepository::delete);

        User user = new User();
        user.setFullName("JWT Test User");
        user.setEmail(TEST_EMAIL);
        user.setPasswordHash(passwordEncoder.encode(TEST_PASSWORD));
        user.setRole(UserRole.CUSTOMER);
        user.setActive(true);
        testUser = userRepository.save(user);
    }

    @Test
    void login_issuesJwtPair_andStoresOnlySha256HashInDb() throws Exception {
        Map<String, Object> login = performLogin();

        String accessToken = (String) login.get("accessToken");
        String refreshToken = (String) login.get("refreshToken");

        assertThat(login.get("tokenType")).isEqualTo("Bearer");
        assertThat(accessToken).isNotBlank();
        assertThat(refreshToken).isNotBlank();
        assertThat(((Number) login.get("expiresIn")).longValue()).isPositive();
        assertThat(((Number) login.get("refreshExpiresIn")).longValue()).isPositive();

        // DB must store only SHA-256 hash, never the raw refresh JWT
        RefreshToken stored = refreshTokenRepository.findAll().get(0);
        assertThat(stored.getTokenHash()).isEqualTo(JwtService.sha256Hex(refreshToken));
        assertThat(stored.getTokenHash()).isNotEqualTo(refreshToken);
        assertThat(stored.isRevoked()).isFalse();

        // Protected customer endpoint succeeds with valid Bearer access token
        mockMvc.perform(get("/api/v1/users/" + testUser.getId() + "/cart")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
            .andExpect(status().isOk());

        // Same CUSTOMER token is forbidden on ADMIN endpoint (Phase 4 RBAC)
        mockMvc.perform(get("/api/v1/admin/outbox")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void malformedTamperedAndWrongTypeTokens_areRejectedWith401() throws Exception {
        Map<String, Object> login = performLogin();
        String accessToken = (String) login.get("accessToken");
        String refreshToken = (String) login.get("refreshToken");

        // Missing Authorization header
        mockMvc.perform(get("/api/v1/admin/outbox"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.status").value(401));

        // Malformed token
        mockMvc.perform(get("/api/v1/admin/outbox")
                .header(HttpHeaders.AUTHORIZATION, "Bearer not-a-jwt"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.detail").value("Access token is invalid."));

        // Tampered signature (flip a significant character near the middle of the signature —
        // the very last char of a 256-bit HS256 Base64url signature contains 2 unused padding bits)
        int tamperIdx = accessToken.length() - 10;
        char orig = accessToken.charAt(tamperIdx);
        char replacement = (orig == 'A') ? 'B' : 'A';
        String tampered = accessToken.substring(0, tamperIdx) + replacement + accessToken.substring(tamperIdx + 1);
        mockMvc.perform(get("/api/v1/admin/outbox")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tampered))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.detail").value("Access token is invalid."));

        // Refresh token rejected on protected API route
        mockMvc.perform(get("/api/v1/admin/outbox")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + refreshToken))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.detail").value("Invalid token type."));

        // Access token rejected on /auth/refresh
        mockMvc.perform(post("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("refreshToken", accessToken))))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.detail").value("Invalid token type."));
    }

    @Test
    void expiredAccessToken_isRejectedWithClear401() {
        JwtProperties props = new JwtProperties();
        props.setSecret(Base64.getEncoder().encodeToString(
            "shopsphere-unit-test-secret-key-32-bytes!".getBytes()));
        props.setAllowEphemeralSecret(false);
        props.setAccessTokenTtl(Duration.ofSeconds(-5)); // already expired

        JwtService shortLived = new JwtService(props);
        String expired = shortLived.generateAccessToken(testUser, null).token();

        assertThatThrownBy(() -> shortLived.parseAndValidateAccessToken(expired))
            .hasMessageContaining("expired");
    }

    @Test
    void disabledUserWithValidToken_isRejectedImmediately() throws Exception {
        Map<String, Object> login = performLogin();
        String accessToken = (String) login.get("accessToken");

        // Disable account after login while token is still unexpired
        testUser.setActive(false);
        userRepository.saveAndFlush(testUser);

        mockMvc.perform(get("/api/v1/users/" + testUser.getId() + "/cart")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.detail").value("Account is disabled."));
    }

    @Test
    void refreshRotation_andReplayDetection_revokeEntireFamily() throws Exception {
        Map<String, Object> login = performLogin();
        String firstRefresh = (String) login.get("refreshToken");

        // First refresh rotates token cleanly
        MvcResult refreshRes = mockMvc.perform(post("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("refreshToken", firstRefresh))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accessToken").isNotEmpty())
            .andExpect(jsonPath("$.refreshToken").isNotEmpty())
            .andReturn();

        @SuppressWarnings("unchecked")
        Map<String, Object> rotated = objectMapper.readValue(
            refreshRes.getResponse().getContentAsString(), Map.class);
        String secondRefresh = (String) rotated.get("refreshToken");
        assertThat(secondRefresh).isNotEqualTo(firstRefresh);

        RefreshToken oldRecord = refreshTokenRepository
            .findByTokenHash(JwtService.sha256Hex(firstRefresh)).orElseThrow();
        assertThat(oldRecord.isRevoked()).isTrue();
        assertThat(oldRecord.getReplacedByJti()).isNotBlank();

        // Replay attack: presenting old rotated refresh token must fail AND revoke the newer token family
        mockMvc.perform(post("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("refreshToken", firstRefresh))))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.detail").value("Refresh token has been revoked."));

        // Even the newer rotated token must now be revoked because the family was compromised
        mockMvc.perform(post("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("refreshToken", secondRefresh))))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void logout_revokesRefreshTokenFamily() throws Exception {
        Map<String, Object> login = performLogin();
        String refreshToken = (String) login.get("refreshToken");

        mockMvc.perform(post("/api/v1/auth/logout")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("refreshToken", refreshToken))))
            .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("refreshToken", refreshToken))))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void jwtService_failsFastWhenSecretMissingOrTooShortInStrictMode() {
        JwtProperties missing = new JwtProperties();
        missing.setSecret("");
        missing.setAllowEphemeralSecret(false);
        assertThatThrownBy(() -> new JwtService(missing))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("JWT_SECRET");

        JwtProperties tooShort = new JwtProperties();
        tooShort.setSecret("short-key");
        tooShort.setAllowEphemeralSecret(false);
        assertThatThrownBy(() -> new JwtService(tooShort))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("too short");
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> performLogin() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "email", TEST_EMAIL,
                    "password", TEST_PASSWORD
                ))))
            .andExpect(status().isOk())
            .andReturn();

        return objectMapper.readValue(result.getResponse().getContentAsString(), Map.class);
    }
}
