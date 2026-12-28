package com.mss.shopsphere_backend.auth.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mss.shopsphere_backend.auth.dto.AuthDtos.MessageResponse;
import com.mss.shopsphere_backend.auth.dto.AuthDtos.VerifyOtpResponse;
import com.mss.shopsphere_backend.auth.entity.PasswordResetOtp;
import com.mss.shopsphere_backend.auth.exception.InvalidOtpException;
import com.mss.shopsphere_backend.auth.repository.PasswordResetOtpRepository;
import com.mss.shopsphere_backend.auth.repository.RefreshTokenRepository;
import com.mss.shopsphere_backend.auth.security.JwtService;
import com.mss.shopsphere_backend.notification.service.EmailTemplateService;
import com.mss.shopsphere_backend.user.entity.User;
import com.mss.shopsphere_backend.user.repository.UserRepository;

import jakarta.mail.internet.MimeMessage;

/**
 * Implements OTP-based password recovery with:
 *  - Cryptographically secure 6-digit OTP generation (SecureRandom)
 *  - Per-OTP random salt + SHA-256 hash storage (constant-time verification)
 *  - Expiration TTL, max verification attempts, resend cooldown, and hourly rate limit
 *  - Email-enumeration protection (generic 200 OK regardless of account existence)
 *  - Pessimistic row locks for concurrent OTP verification and single-use reset token consumption
 *  - Full revocation of existing refresh tokens upon successful password reset
 *  - Reuses existing SMTP config; safe LOG_ONLY mode never logs raw OTP values
 */
@Service
public class PasswordResetService {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetService.class);
    private static final String GENERIC_SENT_MESSAGE =
        "If an active account exists for that email, a verification code has been sent.";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final PasswordResetOtpRepository otpRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final EmailTemplateService emailTemplateService;
    private final boolean mailEnabled;
    private final String fromAddress;
    private final String testRecipient;
    private final Duration otpTtl;
    private final Duration resetTokenTtl;
    private final Duration resendCooldown;
    private final int maxAttempts;
    private final int maxRequestsPerHour;

    public PasswordResetService(
            UserRepository userRepository,
            PasswordResetOtpRepository otpRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            ObjectProvider<JavaMailSender> mailSenderProvider,
            EmailTemplateService emailTemplateService,
            @Value("${shopsphere.mail.enabled:false}") boolean mailEnabled,
            @Value("${shopsphere.mail.from:no-reply@shopsphere.demo}") String fromAddress,
            @Value("${shopsphere.mail.test-recipient:}") String testRecipient,
            @Value("${shopsphere.password-reset.otp-ttl:10m}") Duration otpTtl,
            @Value("${shopsphere.password-reset.reset-token-ttl:10m}") Duration resetTokenTtl,
            @Value("${shopsphere.password-reset.resend-cooldown:60s}") Duration resendCooldown,
            @Value("${shopsphere.password-reset.max-attempts:5}") int maxAttempts,
            @Value("${shopsphere.password-reset.max-requests-per-hour:5}") int maxRequestsPerHour) {
        this.userRepository = userRepository;
        this.otpRepository = otpRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.mailSenderProvider = mailSenderProvider;
        this.emailTemplateService = emailTemplateService;
        this.mailEnabled = mailEnabled;
        this.fromAddress = fromAddress;
        this.testRecipient = testRecipient;
        this.otpTtl = otpTtl;
        this.resetTokenTtl = resetTokenTtl;
        this.resendCooldown = resendCooldown;
        this.maxAttempts = maxAttempts;
        this.maxRequestsPerHour = maxRequestsPerHour;
    }

    @Transactional
    public MessageResponse requestOtp(String rawEmail) {
        String email = normalizeEmail(rawEmail);
        User user = userRepository.findByEmailIgnoreCase(email).orElse(null);

        if (user == null || !Boolean.TRUE.equals(user.getActive())) {
            // Email-enumeration protection: return identical response for unknown/disabled accounts
            return new MessageResponse(GENERIC_SENT_MESSAGE);
        }

        Instant now = Instant.now();

        // Resend cooldown check
        var latestCreated = otpRepository.findLatestCreatedAt(user.getId());
        if (latestCreated.isPresent() && latestCreated.get().plus(resendCooldown).isAfter(now)) {
            log.debug("OTP request throttled by resend cooldown: userId={}", user.getId());
            return new MessageResponse(GENERIC_SENT_MESSAGE);
        }

        // Per-user hourly rate limit check
        long recentCount = otpRepository.countRecentRequests(user.getId(), now.minus(Duration.ofHours(1)));
        if (recentCount >= maxRequestsPerHour) {
            log.warn("OTP request throttled by hourly rate limit: userId={}", user.getId());
            return new MessageResponse(GENERIC_SENT_MESSAGE);
        }

        // Invalidate any previously issued open OTPs for this user
        otpRepository.invalidateOpenOtpsForUser(user.getId(), now);

        String otp = generateSixDigitOtp();
        String salt = generateSaltHex();

        PasswordResetOtp record = new PasswordResetOtp();
        record.setUser(user);
        record.setOtpSalt(salt);
        record.setOtpHash(hashOtp(otp, salt));
        record.setAttempts(0);
        record.setMaxAttempts(maxAttempts);
        record.setExpiresAt(now.plus(otpTtl));
        otpRepository.save(record);

        deliverOtpEmail(user, otp);
        return new MessageResponse(GENERIC_SENT_MESSAGE);
    }

    /**
     * Verifies the submitted OTP under a pessimistic row lock.
     * Uses noRollbackFor so failed attempt increments commit to the database.
     */
    @Transactional(noRollbackFor = InvalidOtpException.class)
    public VerifyOtpResponse verifyOtp(String rawEmail, String submittedOtp) {
        String email = normalizeEmail(rawEmail);
        Instant now = Instant.now();

        PasswordResetOtp record = otpRepository.findLatestActiveOtpForUpdate(email)
            .orElseThrow(() -> new InvalidOtpException("Invalid or expired verification code."));

        if (!record.getExpiresAt().isAfter(now)) {
            record.setConsumedAt(now);
            otpRepository.save(record);
            throw new InvalidOtpException("Verification code has expired.");
        }

        if (record.getAttempts() >= record.getMaxAttempts()) {
            record.setConsumedAt(now);
            otpRepository.save(record);
            throw new InvalidOtpException("Too many failed attempts. Request a new verification code.");
        }

        String expectedHash = record.getOtpHash();
        String candidateHash = hashOtp(submittedOtp.trim(), record.getOtpSalt());
        boolean matched = MessageDigest.isEqual(
            expectedHash.getBytes(StandardCharsets.UTF_8),
            candidateHash.getBytes(StandardCharsets.UTF_8)
        );

        if (!matched) {
            int nextAttempts = record.getAttempts() + 1;
            record.setAttempts(nextAttempts);
            if (nextAttempts >= record.getMaxAttempts()) {
                record.setConsumedAt(now);
            }
            otpRepository.save(record);
            log.warn("Invalid OTP attempt: userId={}, attempts={}/{}",
                record.getUser().getId(), nextAttempts, record.getMaxAttempts());
            throw new InvalidOtpException("Invalid verification code.");
        }

        // OTP verified: invalidate OTP and issue single-use short-lived reset token (only hash stored)
        String rawResetToken = generateResetToken();
        record.setVerifiedAt(now);
        record.setResetTokenHash(JwtService.sha256Hex(rawResetToken));
        record.setResetExpiresAt(now.plus(resetTokenTtl));
        otpRepository.save(record);

        log.info("Password reset OTP verified: userId={}", record.getUser().getId());
        return new VerifyOtpResponse(rawResetToken, resetTokenTtl.toSeconds());
    }

    /**
     * Completes the password reset atomically under a pessimistic row lock:
     * marks the reset token consumed, hashes the new password with BCrypt(12),
     * and revokes all existing refresh tokens for the user.
     */
    @Transactional(noRollbackFor = InvalidOtpException.class)
    public MessageResponse resetPassword(String rawEmail, String rawResetToken, String newPassword) {
        String email = normalizeEmail(rawEmail);
        Instant now = Instant.now();

        String hash = JwtService.sha256Hex(rawResetToken.trim());
        PasswordResetOtp record = otpRepository.findByResetTokenHashForUpdate(hash)
            .orElseThrow(() -> new InvalidOtpException("Reset token is invalid or has already been used."));

        User user = record.getUser();
        if (!user.getEmail().equalsIgnoreCase(email)
                || record.getVerifiedAt() == null
                || record.getConsumedAt() != null
                || record.getResetExpiresAt() == null
                || !record.getResetExpiresAt().isAfter(now)) {
            if (record.getConsumedAt() == null) {
                record.setConsumedAt(now);
                record.setResetTokenHash(null);
                otpRepository.save(record);
            }
            throw new InvalidOtpException("Reset token is invalid or expired.");
        }

        // Single-use consumption
        record.setConsumedAt(now);
        record.setResetTokenHash(null);
        otpRepository.save(record);

        // Hash and save new password
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        // Revoke all active refresh token families so old sessions cannot refresh
        int revoked = refreshTokenRepository.revokeAllForUser(user.getId(), now);
        log.info("Password reset completed: userId={}, revokedRefreshTokens={}", user.getId(), revoked);

        return new MessageResponse("Password reset successful. Please log in with your new password.");
    }

    private void deliverOtpEmail(User user, String otp) {
        int expiryMinutes = (int) Math.max(1, otpTtl.toMinutes());
        JavaMailSender sender = mailSenderProvider.getIfAvailable();

        String destination = (testRecipient != null && !testRecipient.isBlank())
            ? testRecipient
            : user.getEmail();

        if (!mailEnabled || sender == null) {
            // Safe LOG_ONLY mode — deliberately never logs the raw OTP value
            log.info("[SMTP LOG_ONLY] Prepared password-reset OTP email (userId={}, expiresInMinutes={}).",
                user.getId(), expiryMinutes);
            return;
        }

        try {
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, "UTF-8");
            helper.setFrom(fromAddress);
            helper.setTo(destination);
            helper.setSubject("ShopSphere — Password Reset Verification Code");
            helper.setText(emailTemplateService.buildPasswordResetOtpHtml(otp, expiryMinutes), true);
            sender.send(message);
            log.info("[SMTP SENT] Delivered password-reset OTP email for userId={}.", user.getId());
        } catch (Exception ex) {
            // Do not leak SMTP errors or raw OTPs to callers
            log.error("Failed to send password-reset OTP email for userId={}: {}",
                user.getId(), ex.getMessage());
        }
    }

    public static String hashOtp(String otp, String salt) {
        return JwtService.sha256Hex(otp + ":" + salt);
    }

    private String generateSixDigitOtp() {
        int code = SECURE_RANDOM.nextInt(1_000_000);
        return String.format("%06d", code);
    }

    private String generateSaltHex() {
        byte[] bytes = new byte[16];
        SECURE_RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    private String generateResetToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
