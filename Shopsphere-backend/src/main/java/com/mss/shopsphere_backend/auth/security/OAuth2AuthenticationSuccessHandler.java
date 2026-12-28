package com.mss.shopsphere_backend.auth.security;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import com.mss.shopsphere_backend.auth.service.RefreshTokenService;
import com.mss.shopsphere_backend.user.entity.User;
import com.mss.shopsphere_backend.user.entity.UserRole;
import com.mss.shopsphere_backend.vendor.entity.Vendor;
import com.mss.shopsphere_backend.vendor.repository.VendorRepository;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Issues ShopSphere JWT access + refresh tokens after successful Google OAuth2 authentication
 * and redirects to the validated Angular callback URL with tokens placed in the URL fragment (#)
 * so tokens are never transmitted to servers, logged in HTTP access logs, or leaked via Referer.
 */
@Component
public class OAuth2AuthenticationSuccessHandler implements AuthenticationSuccessHandler {

    private static final Logger log = LoggerFactory.getLogger(OAuth2AuthenticationSuccessHandler.class);

    private final OAuth2AccountService accountService;
    private final RefreshTokenService refreshTokenService;
    private final VendorRepository vendorRepository;
    private final String redirectUri;
    private final Set<String> allowedOrigins;

    public OAuth2AuthenticationSuccessHandler(
            OAuth2AccountService accountService,
            RefreshTokenService refreshTokenService,
            VendorRepository vendorRepository,
            @Value("${shopsphere.oauth2.redirect-uri:http://localhost:4200/auth/callback}") String redirectUri,
            @Value("${shopsphere.cors.allowed-origins:http://localhost:4200}") String allowedOriginsCsv) {
        this.accountService = accountService;
        this.refreshTokenService = refreshTokenService;
        this.vendorRepository = vendorRepository;
        this.redirectUri = redirectUri;
        this.allowedOrigins = Arrays.stream(allowedOriginsCsv.split(","))
            .map(String::trim)
            .filter(s -> !s.isEmpty())
            .collect(Collectors.toSet());
        validateRedirectUri(redirectUri, this.allowedOrigins);
    }

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication) throws IOException {

        if (!(authentication.getPrincipal() instanceof OAuth2User oauth2User)) {
            redirectError(response, "Google authentication returned an unexpected principal.");
            return;
        }

        try {
            User user = accountService.resolveOrCreateGoogleUser(oauth2User);
            Vendor vendor = user.getRole() == UserRole.VENDOR
                ? vendorRepository.findByUser_Id(user.getId()).orElse(null)
                : null;

            RefreshTokenService.TokenPair pair = refreshTokenService.issueNewFamily(user, vendor);
            log.info("Google OAuth2 login succeeded: userId={}, role={}", user.getId(), user.getRole());

            String fragment = "access_token=" + enc(pair.accessToken())
                + "&refresh_token=" + enc(pair.refreshToken())
                + "&token_type=Bearer"
                + "&expires_in=" + pair.expiresIn()
                + "&refresh_expires_in=" + pair.refreshExpiresIn();

            response.sendRedirect(redirectUri + "#" + fragment);
        } catch (OAuth2AuthenticationException ex) {
            redirectError(response, ex.getError().getDescription());
        }
    }

    private void redirectError(HttpServletResponse response, String message) throws IOException {
        String safe = (message == null || message.isBlank()) ? "Google sign-in failed." : message;
        response.sendRedirect(redirectUri + "#error=" + enc(safe));
    }

    private String enc(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private void validateRedirectUri(String uriString, Set<String> origins) {
        URI parsed = URI.create(uriString);
        String origin = parsed.getScheme() + "://" + parsed.getAuthority();
        if (!origins.contains(origin)) {
            throw new IllegalStateException(
                "OAuth2 redirect URI origin (" + origin + ") is not listed in shopsphere.cors.allowed-origins.");
        }
    }
}
