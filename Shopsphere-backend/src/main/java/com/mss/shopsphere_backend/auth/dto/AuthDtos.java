package com.mss.shopsphere_backend.auth.dto;

import java.time.LocalDateTime;

import com.mss.shopsphere_backend.user.entity.UserRole;
import com.mss.shopsphere_backend.vendor.entity.VendorStatus;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Authentication request and response DTOs.
 * Notice:
 *  - No role field is accepted from public registration requests (prevents role escalation).
 *  - Password hash is never included in any response DTO.
 *  - Max password length is 72 characters to respect BCrypt's 72-byte input limit.
 */
public final class AuthDtos {

    private AuthDtos() {}

    public static final String PASSWORD_REGEX =
        "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9\\s]).{8,72}$";

    public static final String PASSWORD_MESSAGE =
        "Password must be 8-72 characters and include uppercase, lowercase, a digit, and a special character.";

    public record CustomerRegisterRequest(
        @NotBlank(message = "Full name is required.")
        @Size(max = 100, message = "Full name must not exceed 100 characters.")
        String fullName,

        @NotBlank(message = "Email is required.")
        @Email(message = "Enter a valid email address.")
        @Size(max = 150, message = "Email must not exceed 150 characters.")
        String email,

        @NotBlank(message = "Password is required.")
        @Pattern(regexp = PASSWORD_REGEX, message = PASSWORD_MESSAGE)
        String password
    ) {}

    public record VendorRegisterRequest(
        @NotBlank(message = "Full name is required.")
        @Size(max = 100, message = "Full name must not exceed 100 characters.")
        String fullName,

        @NotBlank(message = "Email is required.")
        @Email(message = "Enter a valid email address.")
        @Size(max = 150, message = "Email must not exceed 150 characters.")
        String email,

        @NotBlank(message = "Password is required.")
        @Pattern(regexp = PASSWORD_REGEX, message = PASSWORD_MESSAGE)
        String password,

        @NotBlank(message = "Business name is required.")
        @Size(max = 150, message = "Business name must not exceed 150 characters.")
        String businessName,

        @NotBlank(message = "Phone number is required.")
        @Pattern(regexp = "^\\+?[0-9]{10,15}$", message = "Phone number must be 10-15 digits.")
        String phone,

        @Size(max = 500, message = "Description must not exceed 500 characters.")
        String description
    ) {}

    public record LoginRequest(
        @NotBlank(message = "Email is required.")
        @Email(message = "Enter a valid email address.")
        @Size(max = 150, message = "Email must not exceed 150 characters.")
        String email,

        @NotBlank(message = "Password is required.")
        @Size(max = 72, message = "Password must not exceed 72 characters.")
        String password
    ) {}

    public record AuthUserResponse(
        Long id,
        String fullName,
        String email,
        UserRole role,
        boolean active,
        Long vendorId,
        VendorStatus vendorStatus,
        LocalDateTime createdAt
    ) {}

    /**
     * Authentication response returned by /login and /refresh.
     * Preserves Phase 1 fields (message, user) and adds Phase 3 JWT bearer + refresh tokens.
     */
    public record LoginResponse(
        String message,
        AuthUserResponse user,
        String tokenType,
        String accessToken,
        long expiresIn,
        String refreshToken,
        long refreshExpiresIn
    ) {}

    public record RefreshTokenRequest(
        @NotBlank(message = "Refresh token is required.")
        String refreshToken
    ) {}

    public record LogoutRequest(
        String refreshToken
    ) {}

    /**
     * Permitted self-service profile update payload.
     * Deliberately excludes role, email, active, and passwordHash to prevent privilege escalation.
     */
    public record UpdateProfileRequest(
        @NotBlank(message = "Full name is required.")
        @Size(max = 100, message = "Full name must not exceed 100 characters.")
        String fullName
    ) {}

    public record ForgotPasswordRequest(
        @NotBlank(message = "Email is required.")
        @Email(message = "Enter a valid email address.")
        @Size(max = 150, message = "Email must not exceed 150 characters.")
        String email
    ) {}

    public record VerifyOtpRequest(
        @NotBlank(message = "Email is required.")
        @Email(message = "Enter a valid email address.")
        @Size(max = 150, message = "Email must not exceed 150 characters.")
        String email,

        @NotBlank(message = "Verification code is required.")
        @Pattern(regexp = "^[0-9]{6}$", message = "Verification code must be 6 digits.")
        String otp
    ) {}

    public record VerifyOtpResponse(
        String resetToken,
        long expiresIn
    ) {}

    public record ResetPasswordRequest(
        @NotBlank(message = "Email is required.")
        @Email(message = "Enter a valid email address.")
        @Size(max = 150, message = "Email must not exceed 150 characters.")
        String email,

        @NotBlank(message = "Reset token is required.")
        String resetToken,

        @NotBlank(message = "New password is required.")
        @Pattern(regexp = PASSWORD_REGEX, message = PASSWORD_MESSAGE)
        String newPassword
    ) {}

    public record MessageResponse(
        String message
    ) {}
}
