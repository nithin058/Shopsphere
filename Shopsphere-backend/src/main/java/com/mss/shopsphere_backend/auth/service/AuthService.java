package com.mss.shopsphere_backend.auth.service;

import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mss.shopsphere_backend.auth.dto.AuthDtos.*;
import com.mss.shopsphere_backend.auth.exception.AccountDisabledException;
import com.mss.shopsphere_backend.auth.exception.EmailAlreadyExistsException;
import com.mss.shopsphere_backend.auth.exception.InvalidCredentialsException;
import com.mss.shopsphere_backend.user.entity.User;
import com.mss.shopsphere_backend.user.entity.UserRole;
import com.mss.shopsphere_backend.user.repository.UserRepository;
import com.mss.shopsphere_backend.vendor.entity.Vendor;
import com.mss.shopsphere_backend.vendor.entity.VendorStatus;
import com.mss.shopsphere_backend.vendor.repository.VendorRepository;

/**
 * Handles password-based customer registration, vendor registration, and login.
 *
 * Security properties:
 *  - Plain-text passwords are never stored, returned, or logged.
 *  - Registration roles are strictly server-assigned (never trusted from clients).
 *  - Login performs a dummy BCrypt check when an account is not found to reduce timing leaks,
 *    and always returns a generic InvalidCredentialsException on unknown email or wrong password.
 *  - Account disabled status is checked only after verifying the password.
 *  - Vendor registration creates User and linked Vendor atomically in one transaction.
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository userRepository;
    private final VendorRepository vendorRepository;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokenService;
    private final String dummyHash;

    public AuthService(
            UserRepository userRepository,
            VendorRepository vendorRepository,
            PasswordEncoder passwordEncoder,
            RefreshTokenService refreshTokenService) {
        this.userRepository = userRepository;
        this.vendorRepository = vendorRepository;
        this.passwordEncoder = passwordEncoder;
        this.refreshTokenService = refreshTokenService;
        // Computed once at startup using the same BCrypt cost factor for timing-safe fallback checks.
        this.dummyHash = passwordEncoder.encode("ShopSphere-Timing-Safe-Dummy-Value!");
    }

    @Transactional
    public AuthUserResponse registerCustomer(CustomerRegisterRequest request) {
        String email = normalizeEmail(request.email());

        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new EmailAlreadyExistsException();
        }

        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(UserRole.CUSTOMER);
        user.setActive(true);

        User saved = saveUserSafely(user);
        log.info("Customer registered: userId={}, role={}", saved.getId(), saved.getRole());

        return toResponse(saved, null);
    }

    @Transactional
    public AuthUserResponse registerVendor(VendorRegisterRequest request) {
        String email = normalizeEmail(request.email());

        if (userRepository.existsByEmailIgnoreCase(email)
                || vendorRepository.existsByEmailIgnoreCase(email)) {
            throw new EmailAlreadyExistsException();
        }

        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(UserRole.VENDOR);
        user.setActive(true);

        User savedUser = saveUserSafely(user);

        Vendor vendor = new Vendor();
        vendor.setUser(savedUser);
        vendor.setBusinessName(request.businessName().trim());
        vendor.setEmail(email);
        vendor.setPhone(request.phone().trim());
        vendor.setDescription(request.description() == null ? null : request.description().trim());
        vendor.setStatus(VendorStatus.PENDING);

        Vendor savedVendor;
        try {
            savedVendor = vendorRepository.saveAndFlush(vendor);
        } catch (DataIntegrityViolationException ex) {
            throw new EmailAlreadyExistsException();
        }

        log.info("Vendor registered: userId={}, vendorId={}, vendorStatus={}",
            savedUser.getId(), savedVendor.getId(), savedVendor.getStatus());

        return toResponse(savedUser, savedVendor);
    }

    @Transactional
    public LoginResponse login(LoginRequest request) {
        String email = normalizeEmail(request.email());

        User user = userRepository.findByEmailIgnoreCase(email).orElse(null);

        if (user == null || user.getPasswordHash() == null || user.getPasswordHash().isBlank()) {
            // Perform dummy BCrypt comparison so response timing resembles a real password check.
            passwordEncoder.matches(request.password(), dummyHash);
            log.warn("Failed login attempt (unknown or non-password account).");
            throw new InvalidCredentialsException();
        }

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            log.warn("Failed login attempt: userId={}", user.getId());
            throw new InvalidCredentialsException();
        }

        if (!Boolean.TRUE.equals(user.getActive())) {
            log.warn("Blocked login for disabled account: userId={}", user.getId());
            throw new AccountDisabledException();
        }

        Vendor vendor = user.getRole() == UserRole.VENDOR
            ? vendorRepository.findByUser_Id(user.getId()).orElse(null)
            : null;

        RefreshTokenService.TokenPair pair = refreshTokenService.issueNewFamily(user, vendor);
        log.info("Login succeeded: userId={}, role={}", user.getId(), user.getRole());

        return new LoginResponse(
            "Login successful.",
            toResponse(user, vendor),
            "Bearer",
            pair.accessToken(),
            pair.expiresIn(),
            pair.refreshToken(),
            pair.refreshExpiresIn()
        );
    }

    public LoginResponse refresh(RefreshTokenRequest request) {
        RefreshTokenService.TokenPair pair = refreshTokenService.rotate(request.refreshToken());
        return new LoginResponse(
            "Token refreshed successfully.",
            toResponse(pair.user(), pair.vendor()),
            "Bearer",
            pair.accessToken(),
            pair.expiresIn(),
            pair.refreshToken(),
            pair.refreshExpiresIn()
        );
    }

    public void logout(LogoutRequest request) {
        if (request != null) {
            refreshTokenService.revoke(request.refreshToken());
        }
    }

    @Transactional(readOnly = true)
    public AuthUserResponse getProfile(Long userId) {
        User user = userRepository.findById(userId)
            .orElseThrow(InvalidCredentialsException::new);
        Vendor vendor = user.getRole() == UserRole.VENDOR
            ? vendorRepository.findByUser_Id(user.getId()).orElse(null)
            : null;
        return toResponse(user, vendor);
    }

    @Transactional
    public AuthUserResponse updateProfile(Long userId, UpdateProfileRequest request) {
        User user = userRepository.findById(userId)
            .orElseThrow(InvalidCredentialsException::new);
        user.setFullName(request.fullName().trim());
        User saved = userRepository.saveAndFlush(user);
        Vendor vendor = saved.getRole() == UserRole.VENDOR
            ? vendorRepository.findByUser_Id(saved.getId()).orElse(null)
            : null;
        log.info("Profile updated: userId={}", saved.getId());
        return toResponse(saved, vendor);
    }

    private User saveUserSafely(User user) {
        try {
            return userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            // Handles concurrent registration race condition where two threads pass existsByEmail simultaneously.
            throw new EmailAlreadyExistsException();
        }
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private AuthUserResponse toResponse(User user, Vendor vendor) {
        return new AuthUserResponse(
            user.getId(),
            user.getFullName(),
            user.getEmail(),
            user.getRole(),
            Boolean.TRUE.equals(user.getActive()),
            vendor == null ? null : vendor.getId(),
            vendor == null ? null : vendor.getStatus(),
            user.getCreatedAt()
        );
    }
}
