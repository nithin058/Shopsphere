package com.mss.shopsphere_backend.auth.security;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Redirects failed Google OAuth2 attempts back to the Angular callback URL
 * with a safe, generic error fragment (never leaks secrets or raw provider payloads).
 */
@Component
public class OAuth2AuthenticationFailureHandler implements AuthenticationFailureHandler {

    private static final Logger log = LoggerFactory.getLogger(OAuth2AuthenticationFailureHandler.class);

    private final String redirectUri;

    public OAuth2AuthenticationFailureHandler(
            @Value("${shopsphere.oauth2.redirect-uri:http://localhost:4200/auth/callback}") String redirectUri) {
        this.redirectUri = redirectUri;
    }

    @Override
    public void onAuthenticationFailure(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException exception) throws IOException {
        log.warn("Google OAuth2 login failed: {}", exception.getClass().getSimpleName());
        String encoded = URLEncoder.encode("Google sign-in could not be completed.", StandardCharsets.UTF_8);
        response.sendRedirect(redirectUri + "#error=" + encoded);
    }
}
