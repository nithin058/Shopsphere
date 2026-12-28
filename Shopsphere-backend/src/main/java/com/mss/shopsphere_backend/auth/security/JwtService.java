package com.mss.shopsphere_backend.auth.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.HexFormat;
import java.util.UUID;

import javax.crypto.SecretKey;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Service;

import com.mss.shopsphere_backend.auth.config.JwtProperties;
import com.mss.shopsphere_backend.auth.exception.InvalidTokenException;
import com.mss.shopsphere_backend.user.entity.User;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

/**
 * Generates and verifies HS256-signed JWT access and refresh tokens.
 *
 * Security properties:
 *  - Never hardcodes a production secret; fails fast if missing or shorter than 256 bits
 *    unless {@code shopsphere.jwt.allow-ephemeral-secret=true} (dev/test only).
 *  - Enforces strict token type separation via the {@code typ} claim ("access" vs "refresh").
 *  - Verifies signature, issuer, expiration, and required claims on every parse.
 *  - Never logs raw tokens or signing keys.
 */
@Service
@EnableConfigurationProperties(JwtProperties.class)
public class JwtService {

    private static final Logger log = LoggerFactory.getLogger(JwtService.class);

    public static final String CLAIM_TYPE = "typ";
    public static final String CLAIM_USER_ID = "uid";
    public static final String CLAIM_ROLE = "role";
    public static final String CLAIM_VENDOR_ID = "vid";
    public static final String TYPE_ACCESS = "access";
    public static final String TYPE_REFRESH = "refresh";
    private static final int MIN_KEY_BYTES = 32; // 256 bits for HS256

    private final SecretKey signingKey;
    private final String issuer;
    private final Duration accessTokenTtl;
    private final Duration refreshTokenTtl;

    public JwtService(JwtProperties properties) {
        this.signingKey = initializeSigningKey(properties);
        this.issuer = properties.getIssuer();
        this.accessTokenTtl = properties.getAccessTokenTtl();
        this.refreshTokenTtl = properties.getRefreshTokenTtl();
        log.info("JWT service initialized (issuer={}, accessTtl={}s, refreshTtl={}s).",
            issuer, accessTokenTtl.toSeconds(), refreshTokenTtl.toSeconds());
    }

    public record IssuedToken(String token, String jti, Instant issuedAt, Instant expiresAt) {}

    public IssuedToken generateAccessToken(User user, Long vendorId) {
        Instant now = Instant.now();
        Instant expiresAt = now.plus(accessTokenTtl);
        String jti = UUID.randomUUID().toString();

        var builder = Jwts.builder()
            .id(jti)
            .issuer(issuer)
            .subject(user.getEmail())
            .claim(CLAIM_TYPE, TYPE_ACCESS)
            .claim(CLAIM_USER_ID, user.getId())
            .claim(CLAIM_ROLE, user.getRole().name())
            .issuedAt(Date.from(now))
            .expiration(Date.from(expiresAt))
            .signWith(signingKey, Jwts.SIG.HS256);

        if (vendorId != null) {
            builder.claim(CLAIM_VENDOR_ID, vendorId);
        }

        return new IssuedToken(builder.compact(), jti, now, expiresAt);
    }

    public IssuedToken generateRefreshToken(User user) {
        Instant now = Instant.now();
        Instant expiresAt = now.plus(refreshTokenTtl);
        String jti = UUID.randomUUID().toString();

        String token = Jwts.builder()
            .id(jti)
            .issuer(issuer)
            .subject(user.getEmail())
            .claim(CLAIM_TYPE, TYPE_REFRESH)
            .claim(CLAIM_USER_ID, user.getId())
            .issuedAt(Date.from(now))
            .expiration(Date.from(expiresAt))
            .signWith(signingKey, Jwts.SIG.HS256)
            .compact();

        return new IssuedToken(token, jti, now, expiresAt);
    }

    /**
     * Parses and validates an access token, rejecting refresh tokens and invalid signatures/expiries.
     */
    public Claims parseAndValidateAccessToken(String token) {
        return parseAndValidate(token, TYPE_ACCESS, "Access token");
    }

    /**
     * Parses and validates a refresh token, rejecting access tokens and invalid signatures/expiries.
     */
    public Claims parseAndValidateRefreshToken(String token) {
        return parseAndValidate(token, TYPE_REFRESH, "Refresh token");
    }

    public long getAccessTokenExpiresInSeconds() {
        return accessTokenTtl.toSeconds();
    }

    public long getRefreshTokenExpiresInSeconds() {
        return refreshTokenTtl.toSeconds();
    }

    /**
     * Computes SHA-256 hex digest for storing refresh tokens safely without keeping raw JWTs in DB.
     */
    public static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable.", ex);
        }
    }

    private Claims parseAndValidate(String token, String expectedType, String label) {
        if (token == null || token.isBlank()) {
            throw new InvalidTokenException(label + " is missing.");
        }

        Claims claims;
        try {
            claims = Jwts.parser()
                .verifyWith(signingKey)
                .requireIssuer(issuer)
                .build()
                .parseSignedClaims(token)
                .getPayload();
        } catch (ExpiredJwtException ex) {
            throw new InvalidTokenException(label + " has expired.");
        } catch (JwtException | IllegalArgumentException ex) {
            throw new InvalidTokenException(label + " is invalid.");
        }

        String actualType = claims.get(CLAIM_TYPE, String.class);
        if (!expectedType.equals(actualType)) {
            throw new InvalidTokenException("Invalid token type.");
        }
        if (claims.getSubject() == null || claims.getSubject().isBlank()) {
            throw new InvalidTokenException(label + " is missing subject claim.");
        }
        return claims;
    }

    private SecretKey initializeSigningKey(JwtProperties properties) {
        String configured = properties.getSecret();
        if (configured == null || configured.isBlank()) {
            if (!properties.isAllowEphemeralSecret()) {
                throw new IllegalStateException(
                    "JWT_SECRET must be configured (minimum 256 bits / 32 bytes) when allow-ephemeral-secret is false.");
            }
            byte[] generated = new byte[MIN_KEY_BYTES];
            new SecureRandom().nextBytes(generated);
            log.warn("JWT_SECRET is not set; using an ephemeral CSPRNG signing key. "
                + "All issued tokens will become invalid on application restart.");
            return Keys.hmacShaKeyFor(generated);
        }

        byte[] keyBytes = decodeSecret(configured.trim());
        if (keyBytes.length < MIN_KEY_BYTES) {
            throw new IllegalStateException(
                "JWT_SECRET is too short (" + keyBytes.length + " bytes). Minimum required is " + MIN_KEY_BYTES + " bytes (256 bits).");
        }
        return Keys.hmacShaKeyFor(keyBytes);
    }

    private byte[] decodeSecret(String value) {
        try {
            byte[] decoded = Base64.getDecoder().decode(value);
            if (decoded.length >= MIN_KEY_BYTES) {
                return decoded;
            }
        } catch (IllegalArgumentException ignored) {
            // Treat as raw UTF-8 secret when not valid Base64
        }
        return value.getBytes(StandardCharsets.UTF_8);
    }
}
