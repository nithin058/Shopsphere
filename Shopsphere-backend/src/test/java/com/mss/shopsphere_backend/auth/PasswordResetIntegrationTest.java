package com.mss.shopsphere_backend.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.mss.shopsphere_backend.auth.entity.PasswordResetOtp;
import com.mss.shopsphere_backend.auth.exception.InvalidOtpException;
import com.mss.shopsphere_backend.auth.repository.PasswordResetOtpRepository;
import com.mss.shopsphere_backend.auth.repository.RefreshTokenRepository;
import com.mss.shopsphere_backend.auth.service.PasswordResetService;
import com.mss.shopsphere_backend.cart.repository.CartRepository;
import com.mss.shopsphere_backend.user.entity.User;
import com.mss.shopsphere_backend.user.entity.UserRole;
import com.mss.shopsphere_backend.user.repository.UserRepository;

import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PasswordResetIntegrationTest {

    private static final String EMAIL = "reset-user@shopsphere.test";
    private static final String OLD_PASSWORD = "OldPassword@123";
    private static final String NEW_PASSWORD = "NewPassword@456";
    private static final String KNOWN_OTP = "482913";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordResetOtpRepository otpRepository;
    @Autowired private RefreshTokenRepository refreshTokenRepository;
    @Autowired private CartRepository cartRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private PasswordResetService passwordResetService;

    private User user;

    @BeforeEach
    void setUp() {
        otpRepository.deleteAll();
        refreshTokenRepository.deleteAll();
        cartRepository.deleteAll();
        userRepository.findByEmailIgnoreCase(EMAIL).ifPresent(userRepository::delete);

        User u = new User();
        u.setFullName("Reset User");
        u.setEmail(EMAIL);
        u.setPasswordHash(passwordEncoder.encode(OLD_PASSWORD));
        u.setRole(UserRole.CUSTOMER);
        u.setActive(true);
        user = userRepository.save(u);
    }

    @AfterEach
    void tearDown() {
        otpRepository.deleteAll();
        refreshTokenRepository.deleteAll();
        cartRepository.deleteAll();
        userRepository.findByEmailIgnoreCase(EMAIL).ifPresent(userRepository::delete);
    }

    @Test
    void forgotPassword_protectsAgainstEmailEnumeration_andEnforcesCooldown() throws Exception {
        MvcResult unknownRes = mockMvc.perform(post("/api/v1/auth/password/forgot")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"nobody@shopsphere.test\"}"))
            .andExpect(status().isOk())
            .andReturn();

        MvcResult knownRes = mockMvc.perform(post("/api/v1/auth/password/forgot")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", EMAIL))))
            .andExpect(status().isOk())
            .andReturn();

        assertThat(unknownRes.getResponse().getContentAsString())
            .isEqualTo(knownRes.getResponse().getContentAsString());
        assertThat(otpRepository.count()).isEqualTo(1);

        // Raw OTP must never be stored in DB (only 64-char SHA-256 hex digest)
        PasswordResetOtp stored = otpRepository.findAll().get(0);
        assertThat(stored.getOtpHash()).hasSize(64);
        assertThat(stored.getOtpSalt()).isNotBlank();

        // Immediate resend is throttled silently by cooldown (still generic 200 OK, no new row)
        mockMvc.perform(post("/api/v1/auth/password/forgot")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", EMAIL))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.message").value(
                "If an active account exists for that email, a verification code has been sent."));
        assertThat(otpRepository.count()).isEqualTo(1);
    }

    @Test
    void fullOtpResetFlow_updatesPassword_revokesRefreshTokens_andBlocksTokenReplay() throws Exception {
        // Log in first so an active refresh token exists
        MvcResult loginRes = mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "email", EMAIL,
                    "password", OLD_PASSWORD
                ))))
            .andExpect(status().isOk())
            .andReturn();
        @SuppressWarnings("unchecked")
        String oldRefreshToken = (String) objectMapper.readValue(
            loginRes.getResponse().getContentAsString(), Map.class).get("refreshToken");

        // Seed OTP with known salted SHA-256 hash
        saveOtp(KNOWN_OTP, Instant.now().plusSeconds(600), 5);

        // Verify OTP -> receive single-use reset token
        MvcResult verifyRes = mockMvc.perform(post("/api/v1/auth/password/verify-otp")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "email", EMAIL,
                    "otp", KNOWN_OTP
                ))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.resetToken").isNotEmpty())
            .andReturn();

        @SuppressWarnings("unchecked")
        String resetToken = (String) objectMapper.readValue(
            verifyRes.getResponse().getContentAsString(), Map.class).get("resetToken");

        // Reusing verified OTP must fail
        mockMvc.perform(post("/api/v1/auth/password/verify-otp")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "email", EMAIL,
                    "otp", KNOWN_OTP
                ))))
            .andExpect(status().isBadRequest());

        // Reset password
        mockMvc.perform(post("/api/v1/auth/password/reset")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "email", EMAIL,
                    "resetToken", resetToken,
                    "newPassword", NEW_PASSWORD
                ))))
            .andExpect(status().isOk());

        // Replay reset token must fail
        mockMvc.perform(post("/api/v1/auth/password/reset")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "email", EMAIL,
                    "resetToken", resetToken,
                    "newPassword", "Another@Pass789"
                ))))
            .andExpect(status().isBadRequest());

        // Old password rejected, new password succeeds, old refresh token revoked
        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "email", EMAIL,
                    "password", OLD_PASSWORD
                ))))
            .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "email", EMAIL,
                    "password", NEW_PASSWORD
                ))))
            .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "refreshToken", oldRefreshToken
                ))))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void wrongOtpAttempts_persistAndLockOutEvenTheValidCode() throws Exception {
        saveOtp(KNOWN_OTP, Instant.now().plusSeconds(600), 3);

        for (int i = 0; i < 3; i++) {
            mockMvc.perform(post("/api/v1/auth/password/verify-otp")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(Map.of(
                        "email", EMAIL,
                        "otp", "000000"
                    ))))
                .andExpect(status().isBadRequest());
        }

        // After 3 failed attempts, OTP is locked/consumed — even the real code fails
        mockMvc.perform(post("/api/v1/auth/password/verify-otp")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "email", EMAIL,
                    "otp", KNOWN_OTP
                ))))
            .andExpect(status().isBadRequest());
    }

    @Test
    void expiredOtp_isRejected() throws Exception {
        saveOtp(KNOWN_OTP, Instant.now().minusSeconds(60), 5);

        mockMvc.perform(post("/api/v1/auth/password/verify-otp")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "email", EMAIL,
                    "otp", KNOWN_OTP
                ))))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.detail").value("Verification code has expired."));
    }

    @Test
    void concurrentOtpVerification_allowsExactlyOneWinner() throws Exception {
        saveOtp(KNOWN_OTP, Instant.now().plusSeconds(600), 5);

        int threads = 5;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger successes = new AtomicInteger();
        AtomicInteger rejections = new AtomicInteger();

        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    passwordResetService.verifyOtp(EMAIL, KNOWN_OTP);
                    successes.incrementAndGet();
                } catch (InvalidOtpException ex) {
                    rejections.incrementAndGet();
                } catch (Exception ex) {
                    // Lock contention or DB serialization conflict also counts as rejected
                    rejections.incrementAndGet();
                }
            }));
        }

        ready.await();
        start.countDown();
        for (Future<?> f : futures) {
            f.get();
        }
        pool.shutdown();

        assertThat(successes.get()).isEqualTo(1);
        assertThat(rejections.get()).isEqualTo(threads - 1);
    }

    private void saveOtp(String rawOtp, Instant expiresAt, int maxAttempts) {
        String salt = "abcdef0123456789abcdef0123456789";
        PasswordResetOtp record = new PasswordResetOtp();
        record.setUser(user);
        record.setOtpSalt(salt);
        record.setOtpHash(PasswordResetService.hashOtp(rawOtp, salt));
        record.setAttempts(0);
        record.setMaxAttempts(maxAttempts);
        record.setExpiresAt(expiresAt);
        otpRepository.saveAndFlush(record);
    }
}
