package com.mss.shopsphere_backend.auth.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Externalized JWT configuration bound to {@code shopsphere.jwt.*}.
 * Signing secret MUST be provided via environment variable (JWT_SECRET) in production.
 */
@ConfigurationProperties(prefix = "shopsphere.jwt")
public class JwtProperties {

    private String secret = "";
    private boolean allowEphemeralSecret = false;
    private String issuer = "shopsphere-api";
    private Duration accessTokenTtl = Duration.ofMinutes(15);
    private Duration refreshTokenTtl = Duration.ofDays(7);

    public String getSecret() {
        return secret;
    }

    public void setSecret(String secret) {
        this.secret = secret;
    }

    public boolean isAllowEphemeralSecret() {
        return allowEphemeralSecret;
    }

    public void setAllowEphemeralSecret(boolean allowEphemeralSecret) {
        this.allowEphemeralSecret = allowEphemeralSecret;
    }

    public String getIssuer() {
        return issuer;
    }

    public void setIssuer(String issuer) {
        this.issuer = issuer;
    }

    public Duration getAccessTokenTtl() {
        return accessTokenTtl;
    }

    public void setAccessTokenTtl(Duration accessTokenTtl) {
        this.accessTokenTtl = accessTokenTtl;
    }

    public Duration getRefreshTokenTtl() {
        return refreshTokenTtl;
    }

    public void setRefreshTokenTtl(Duration refreshTokenTtl) {
        this.refreshTokenTtl = refreshTokenTtl;
    }
}
