package com.mss.shopsphere_backend.auth.controller;

import java.util.Map;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.web.bind.annotation.*;

import com.mss.shopsphere_backend.auth.dto.AuthDtos.*;
import com.mss.shopsphere_backend.auth.security.AuthenticatedUserProvider;
import com.mss.shopsphere_backend.auth.service.AuthService;
import com.mss.shopsphere_backend.auth.service.PasswordResetService;

import jakarta.validation.Valid;

/**
 * Phase 1 authentication endpoints:
 *  - Public customer registration (role always forced to CUSTOMER)
 *  - Public vendor registration (role always forced to VENDOR, creates linked PENDING vendor)
 *  - Password-based login (no public Admin registration endpoint)
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final PasswordResetService passwordResetService;
    private final AuthenticatedUserProvider authUser;
    private final ObjectProvider<ClientRegistrationRepository> clientRegistrationProvider;
    private final boolean googleOAuth2Enabled;

    public AuthController(
            AuthService authService,
            PasswordResetService passwordResetService,
            AuthenticatedUserProvider authUser,
            ObjectProvider<ClientRegistrationRepository> clientRegistrationProvider,
            @Value("${shopsphere.oauth2.google.enabled:false}") boolean googleOAuth2Enabled) {
        this.authService = authService;
        this.passwordResetService = passwordResetService;
        this.authUser = authUser;
        this.clientRegistrationProvider = clientRegistrationProvider;
        this.googleOAuth2Enabled = googleOAuth2Enabled;
    }

    @PostMapping("/register/customer")
    public ResponseEntity<AuthUserResponse> registerCustomer(
            @Valid @RequestBody CustomerRegisterRequest request) {
        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(authService.registerCustomer(request));
    }

    @PostMapping("/register/vendor")
    public ResponseEntity<AuthUserResponse> registerVendor(
            @Valid @RequestBody VendorRegisterRequest request) {
        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(authService.registerVendor(request));
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(
            @Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @PostMapping("/refresh")
    public ResponseEntity<LoginResponse> refresh(
            @Valid @RequestBody RefreshTokenRequest request) {
        return ResponseEntity.ok(authService.refresh(request));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @RequestBody(required = false) LogoutRequest request) {
        authService.logout(request);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<AuthUserResponse> me() {
        return ResponseEntity.ok(authService.getProfile(authUser.currentUserId()));
    }

    @PatchMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<AuthUserResponse> updateMe(
            @Valid @RequestBody UpdateProfileRequest request) {
        return ResponseEntity.ok(authService.updateProfile(authUser.currentUserId(), request));
    }

    @PostMapping("/password/forgot")
    public ResponseEntity<MessageResponse> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request) {
        return ResponseEntity.ok(passwordResetService.requestOtp(request.email()));
    }

    @PostMapping("/password/verify-otp")
    public ResponseEntity<VerifyOtpResponse> verifyOtp(
            @Valid @RequestBody VerifyOtpRequest request) {
        return ResponseEntity.ok(passwordResetService.verifyOtp(request.email(), request.otp()));
    }

    @PostMapping("/password/reset")
    public ResponseEntity<MessageResponse> resetPassword(
            @Valid @RequestBody ResetPasswordRequest request) {
        return ResponseEntity.ok(passwordResetService.resetPassword(
            request.email(), request.resetToken(), request.newPassword()));
    }

    @GetMapping("/oauth2/providers")
    public ResponseEntity<Map<String, Object>> oauth2Providers() {
        boolean googleReady = googleOAuth2Enabled && clientRegistrationProvider.getIfAvailable() != null;
        return ResponseEntity.ok(Map.of(
            "google", googleReady,
            "googleAuthorizationUrl", googleReady ? "/oauth2/authorization/google" : ""
        ));
    }
}
