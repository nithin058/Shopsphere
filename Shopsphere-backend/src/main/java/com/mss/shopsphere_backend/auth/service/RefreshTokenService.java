package com.mss.shopsphere_backend.auth.service;

import java.time.Instant;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mss.shopsphere_backend.auth.entity.RefreshToken;
import com.mss.shopsphere_backend.auth.exception.AccountDisabledException;
import com.mss.shopsphere_backend.auth.exception.InvalidTokenException;
import com.mss.shopsphere_backend.auth.repository.RefreshTokenRepository;
import com.mss.shopsphere_backend.auth.security.JwtService;
import com.mss.shopsphere_backend.auth.security.JwtService.IssuedToken;
import com.mss.shopsphere_backend.user.entity.User;
import com.mss.shopsphere_backend.user.entity.UserRole;
import com.mss.shopsphere_backend.vendor.entity.Vendor;
import com.mss.shopsphere_backend.vendor.repository.VendorRepository;

/**
 * Manages persisted refresh tokens with SHA-256 hashing, single-use rotation,
 * logout revocation, and token-family replay detection.
 */
@Service
public class RefreshTokenService {

    private static final Logger log = LoggerFactory.getLogger(RefreshTokenService.class);

    private final RefreshTokenRepository refreshTokenRepository;
    private final VendorRepository vendorRepository;
    private final JwtService jwtService;

    public RefreshTokenService(
            RefreshTokenRepository refreshTokenRepository,
            VendorRepository vendorRepository,
            JwtService jwtService) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.vendorRepository = vendorRepository;
        this.jwtService = jwtService;
    }

    public record TokenPair(
        String accessToken,
        String refreshToken,
        String refreshJti,
        long expiresIn,
        long refreshExpiresIn,
        User user,
        Vendor vendor
    ) {}

    @Transactional
    public TokenPair issueNewFamily(User user, Vendor vendor) {
        String familyId = UUID.randomUUID().toString();
        return mintAndPersist(user, vendor, familyId);
    }

    /**
     * Rotates a refresh token atomically under a pessimistic row lock.
     * If a previously revoked token is presented again, the entire token family is revoked
     * and the revocation is committed (noRollbackFor = InvalidTokenException.class).
     */
    @Transactional(noRollbackFor = InvalidTokenException.class)
    public TokenPair rotate(String rawRefreshToken) {
        // Verify signature, issuer, expiration, and typ="refresh" first
        jwtService.parseAndValidateRefreshToken(rawRefreshToken);

        String hash = JwtService.sha256Hex(rawRefreshToken);
        RefreshToken existing = refreshTokenRepository.findByTokenHashForUpdate(hash)
            .orElseThrow(() -> new InvalidTokenException("Refresh token is invalid."));

        Instant now = Instant.now();

        if (existing.isRevoked()) {
            // Replay attack detected: invalidate all active tokens belonging to this session family
            int revoked = refreshTokenRepository.revokeFamily(existing.getFamilyId(), now);
            log.warn("Refresh token reuse detected: userId={}, familyRevokedCount={}",
                existing.getUser().getId(), revoked);
            throw new InvalidTokenException("Refresh token has been revoked.");
        }

        if (existing.isExpired(now)) {
            existing.setRevokedAt(now);
            refreshTokenRepository.save(existing);
            throw new InvalidTokenException("Refresh token has expired.");
        }

        User user = existing.getUser();
        if (!Boolean.TRUE.equals(user.getActive())) {
            refreshTokenRepository.revokeFamily(existing.getFamilyId(), now);
            throw new AccountDisabledException();
        }

        Vendor vendor = user.getRole() == UserRole.VENDOR
            ? vendorRepository.findByUser_Id(user.getId()).orElse(null)
            : null;

        TokenPair next = mintAndPersist(user, vendor, existing.getFamilyId());

        existing.setRevokedAt(now);
        existing.setReplacedByJti(next.refreshJti());
        refreshTokenRepository.save(existing);

        log.info("Refresh token rotated: userId={}", user.getId());
        return next;
    }

    /**
     * Revokes the presented refresh token's session family. Safe & idempotent on logout.
     */
    @Transactional
    public void revoke(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return;
        }
        String hash = JwtService.sha256Hex(rawRefreshToken.trim());
        refreshTokenRepository.findByTokenHashForUpdate(hash).ifPresent(token -> {
            int revoked = refreshTokenRepository.revokeFamily(token.getFamilyId(), Instant.now());
            log.info("Logout revoked refresh token family: userId={}, count={}",
                token.getUser().getId(), revoked);
        });
    }

    private TokenPair mintAndPersist(User user, Vendor vendor, String familyId) {
        Long vendorId = vendor == null ? null : vendor.getId();
        IssuedToken access = jwtService.generateAccessToken(user, vendorId);
        IssuedToken refresh = jwtService.generateRefreshToken(user);

        RefreshToken entity = new RefreshToken();
        entity.setUser(user);
        entity.setJti(refresh.jti());
        entity.setFamilyId(familyId);
        entity.setTokenHash(JwtService.sha256Hex(refresh.token()));
        entity.setExpiresAt(refresh.expiresAt());
        refreshTokenRepository.save(entity);

        return new TokenPair(
            access.token(),
            refresh.token(),
            refresh.jti(),
            jwtService.getAccessTokenExpiresInSeconds(),
            jwtService.getRefreshTokenExpiresInSeconds(),
            user,
            vendor
        );
    }
}
