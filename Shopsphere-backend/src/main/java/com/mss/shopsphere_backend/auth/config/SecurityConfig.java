package com.mss.shopsphere_backend.auth.config;

import java.util.Arrays;
import java.util.List;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.mss.shopsphere_backend.auth.security.JwtAuthenticationFilter;
import com.mss.shopsphere_backend.auth.security.OAuth2AuthenticationFailureHandler;
import com.mss.shopsphere_backend.auth.security.OAuth2AuthenticationSuccessHandler;
import com.mss.shopsphere_backend.auth.security.RestAccessDeniedHandler;
import com.mss.shopsphere_backend.auth.security.RestAuthenticationEntryPoint;

/**
 * Core Spring Security configuration for ShopSphere (Phase 2).
 *
 * Compatible with Spring Boot 4.1.2 / Spring Security 7.x:
 *  - Stateless session management (prepares for JWT bearer authentication in Phase 3)
 *  - CSRF disabled because API requests use explicit Authorization headers, not session cookies
 *  - CORS configured inside Spring Security so preflight OPTIONS requests succeed
 *  - Custom RFC 7807 JSON 401 and 403 handlers
 *  - Security headers enabled (X-Content-Type-Options, X-Frame-Options DENY, Referrer-Policy)
 *  - @EnableMethodSecurity enabled for @PreAuthorize rules in Phases 4-6
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final RestAuthenticationEntryPoint authenticationEntryPoint;
    private final RestAccessDeniedHandler accessDeniedHandler;
    private final ObjectProvider<ClientRegistrationRepository> clientRegistrationRepositoryProvider;
    private final OAuth2AuthenticationSuccessHandler oAuth2SuccessHandler;
    private final OAuth2AuthenticationFailureHandler oAuth2FailureHandler;
    private final boolean googleOAuth2Enabled;
    private final String allowedOrigins;

    public SecurityConfig(
            JwtAuthenticationFilter jwtAuthenticationFilter,
            RestAuthenticationEntryPoint authenticationEntryPoint,
            RestAccessDeniedHandler accessDeniedHandler,
            ObjectProvider<ClientRegistrationRepository> clientRegistrationRepositoryProvider,
            OAuth2AuthenticationSuccessHandler oAuth2SuccessHandler,
            OAuth2AuthenticationFailureHandler oAuth2FailureHandler,
            @Value("${shopsphere.oauth2.google.enabled:false}") boolean googleOAuth2Enabled,
            @Value("${shopsphere.cors.allowed-origins:http://localhost:4200}") String allowedOrigins) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.authenticationEntryPoint = authenticationEntryPoint;
        this.accessDeniedHandler = accessDeniedHandler;
        this.clientRegistrationRepositoryProvider = clientRegistrationRepositoryProvider;
        this.oAuth2SuccessHandler = oAuth2SuccessHandler;
        this.oAuth2FailureHandler = oAuth2FailureHandler;
        this.googleOAuth2Enabled = googleOAuth2Enabled;
        this.allowedOrigins = allowedOrigins;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            // Stateless REST API using Authorization headers (Phase 3 JWT), not browser cookies
            .csrf(csrf -> csrf.disable())
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .httpBasic(basic -> basic.disable())
            .formLogin(form -> form.disable())
            .logout(logout -> logout.disable())
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint(authenticationEntryPoint)
                .accessDeniedHandler(accessDeniedHandler)
            )
            .headers(headers -> headers
                .frameOptions(frame -> frame.deny())
                .referrerPolicy(ref -> ref.policy(
                    ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
            )
            .authorizeHttpRequests(auth -> auth
                // CORS preflight and servlet error dispatch
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                .requestMatchers("/error").permitAll()

                // Public authentication endpoints
                .requestMatchers(HttpMethod.GET, "/api/v1/auth/oauth2/providers").permitAll()
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/v1/auth/register/customer",
                    "/api/v1/auth/register/vendor",
                    "/api/v1/auth/login",
                    "/api/v1/auth/refresh",
                    "/api/v1/auth/logout",
                    "/api/v1/auth/password/forgot",
                    "/api/v1/auth/password/verify-otp",
                    "/api/v1/auth/password/reset"
                ).permitAll()
                .requestMatchers("/oauth2/**", "/login/oauth2/**").permitAll()

                // Public storefront read endpoints
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/v1/products",
                    "/api/v1/products/{id}",
                    "/api/v1/products/best-sellers",
                    "/api/v1/products/thumbnails",
                    "/api/v1/products/{productId}/images",
                    "/api/v1/categories/**",
                    "/api/v1/vendors",
                    "/api/v1/vendors/{id}",
                    "/api/v1/inventory/products/{productId}"
                ).permitAll()

                // Storefront AI shopping assistant (no PII sent to external AI)
                .requestMatchers(HttpMethod.POST, "/api/v1/chat").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/v1/chat/conversations/**").permitAll()

                // Public health/info monitoring & Swagger UI (Swagger disabled in prod profile)
                .requestMatchers(
                    "/actuator/health",
                    "/actuator/health/**",
                    "/actuator/info",
                    "/swagger-ui.html",
                    "/swagger-ui/**",
                    "/v3/api-docs/**"
                ).permitAll()

                // Operational metrics & Prometheus restricted to ADMIN
                .requestMatchers("/actuator/**").hasRole("ADMIN")

                // Platform administration endpoints (ADMIN only)
                .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET, "/api/v1/users").hasRole("ADMIN")
                .requestMatchers(HttpMethod.POST, "/api/v1/categories/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PUT, "/api/v1/categories/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.DELETE, "/api/v1/categories/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.POST, "/api/v1/vendors").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PATCH, "/api/v1/vendors/{id}/status").hasRole("ADMIN")
                .requestMatchers(HttpMethod.DELETE, "/api/v1/vendors/{id}").hasRole("ADMIN")

                // Vendor + Admin catalog, image, inventory, and vendor-order operations
                // (fine-grained resource ownership checks added in Phase 6)
                .requestMatchers(HttpMethod.POST, "/api/v1/products/**").hasAnyRole("VENDOR", "ADMIN")
                .requestMatchers(HttpMethod.PUT, "/api/v1/products/**").hasAnyRole("VENDOR", "ADMIN")
                .requestMatchers(HttpMethod.PATCH, "/api/v1/products/**").hasAnyRole("VENDOR", "ADMIN")
                .requestMatchers(HttpMethod.DELETE, "/api/v1/products/**").hasAnyRole("VENDOR", "ADMIN")
                .requestMatchers(HttpMethod.PUT, "/api/v1/vendors/{id}").hasAnyRole("VENDOR", "ADMIN")
                .requestMatchers(HttpMethod.GET, "/api/v1/vendors/{vendorId}/dashboard").hasAnyRole("VENDOR", "ADMIN")
                .requestMatchers(HttpMethod.GET, "/api/v1/vendors/{vendorId}/orders").hasAnyRole("VENDOR", "ADMIN")
                .requestMatchers(HttpMethod.PATCH, "/api/v1/vendors/{vendorId}/orders/{vendorOrderId}/status").hasAnyRole("VENDOR", "ADMIN")
                .requestMatchers(HttpMethod.GET, "/api/v1/inventory").hasAnyRole("VENDOR", "ADMIN")
                .requestMatchers(HttpMethod.POST, "/api/v1/inventory/**").hasAnyRole("VENDOR", "ADMIN")
                .requestMatchers(HttpMethod.PUT, "/api/v1/inventory/**").hasAnyRole("VENDOR", "ADMIN")
                .requestMatchers(HttpMethod.PATCH, "/api/v1/inventory/**").hasAnyRole("VENDOR", "ADMIN")

                // Authenticated profile endpoints (any logged-in role)
                .requestMatchers("/api/v1/auth/me").authenticated()

                // Identity-derived customer self-service endpoints (CUSTOMER only)
                .requestMatchers("/api/v1/me/**").hasRole("CUSTOMER")

                // Customer shopping & checkout endpoints: CUSTOMER only (ownership checked against SecurityContext)
                .requestMatchers("/api/v1/users/{userId}/cart/**").hasRole("CUSTOMER")
                .requestMatchers("/api/v1/checkout/**").hasRole("CUSTOMER")

                // Order viewing/cancellation: owning CUSTOMER or ADMIN for oversight/support
                .requestMatchers("/api/v1/orders/**").hasAnyRole("CUSTOMER", "ADMIN")
                .requestMatchers("/api/v1/users/{userId}/orders/**").hasAnyRole("CUSTOMER", "ADMIN")

                // Fail-closed default for any other endpoint
                .anyRequest().authenticated()
            )
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        if (googleOAuth2Enabled && clientRegistrationRepositoryProvider.getIfAvailable() != null) {
            http.oauth2Login(oauth2 -> oauth2
                .successHandler(oAuth2SuccessHandler)
                .failureHandler(oAuth2FailureHandler)
            );
        }

        return http.build();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        List<String> origins = Arrays.stream(allowedOrigins.split(","))
            .map(String::trim)
            .filter(s -> !s.isEmpty())
            .toList();
        config.setAllowedOrigins(origins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setExposedHeaders(List.of("Location", "Authorization"));
        config.setAllowCredentials(false);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
