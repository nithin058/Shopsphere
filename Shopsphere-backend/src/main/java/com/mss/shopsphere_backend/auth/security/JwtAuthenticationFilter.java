package com.mss.shopsphere_backend.auth.security;

import java.io.IOException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.mss.shopsphere_backend.auth.exception.InvalidTokenException;

import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Extracts and validates {@code Authorization: Bearer <jwt>} on each incoming request.
 *
 * Security properties:
 *  - Only accepts tokens with {@code typ = "access"} (refresh tokens are rejected on API routes).
 *  - Re-checks account existence and {@code isEnabled()} via {@link CustomUserDetailsService}
 *    so disabled accounts lose API access immediately without waiting for token expiry.
 *  - Never logs raw Authorization headers or JWT strings.
 *  - Leaves SecurityContext empty on invalid tokens so protected routes trigger a clean RFC 7807 401
 *    while public routes still remain reachable if desired.
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);
    private static final String BEARER_PREFIX = "Bearer ";
    public static final String AUTH_ERROR_ATTR = "shopsphere.auth.error";

    private final JwtService jwtService;
    private final CustomUserDetailsService userDetailsService;

    public JwtAuthenticationFilter(
            JwtService jwtService,
            CustomUserDetailsService userDetailsService) {
        this.jwtService = jwtService;
        this.userDetailsService = userDetailsService;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = header.substring(BEARER_PREFIX.length()).trim();
        if (token.isEmpty()) {
            request.setAttribute(AUTH_ERROR_ATTR, "Access token is missing.");
            SecurityContextHolder.clearContext();
            filterChain.doFilter(request, response);
            return;
        }

        try {
            Claims claims = jwtService.parseAndValidateAccessToken(token);
            String email = claims.getSubject();

            if (SecurityContextHolder.getContext().getAuthentication() == null) {
                UserDetails userDetails = userDetailsService.loadUserByUsername(email);
                if (!userDetails.isEnabled()) {
                    request.setAttribute(AUTH_ERROR_ATTR, "Account is disabled.");
                    SecurityContextHolder.clearContext();
                    filterChain.doFilter(request, response);
                    return;
                }

                UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                    userDetails,
                    null,
                    userDetails.getAuthorities()
                );
                auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(auth);
            }
        } catch (InvalidTokenException ex) {
            // Safe error message only — never log the token value
            log.debug("Rejected JWT on {} {}: {}", request.getMethod(), request.getRequestURI(), ex.getMessage());
            request.setAttribute(AUTH_ERROR_ATTR, ex.getMessage());
            SecurityContextHolder.clearContext();
        } catch (UsernameNotFoundException ex) {
            request.setAttribute(AUTH_ERROR_ATTR, "Access token is invalid.");
            SecurityContextHolder.clearContext();
        }

        filterChain.doFilter(request, response);
    }
}
