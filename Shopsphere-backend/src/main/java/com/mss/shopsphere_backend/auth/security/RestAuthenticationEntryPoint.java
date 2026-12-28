package com.mss.shopsphere_backend.auth.security;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Returns a consistent RFC 7807 ProblemDetail JSON response with HTTP 401
 * when an unauthenticated request targets a protected endpoint.
 */
@Component
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    @Override
    public void commence(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException authException) throws IOException {

        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);

        String path = escapeJson(request.getRequestURI());
        Object customDetail = request.getAttribute(JwtAuthenticationFilter.AUTH_ERROR_ATTR);
        String detail = customDetail instanceof String s && !s.isBlank()
            ? escapeJson(s)
            : "Authentication is required to access this resource.";

        String body = """
            {"type":"about:blank","title":"Unauthorized","status":401,"detail":"%s","instance":"%s"}
            """.formatted(detail, path).trim();

        response.getWriter().write(body);
    }

    private String escapeJson(String value) {
        if (value == null) return "";
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
