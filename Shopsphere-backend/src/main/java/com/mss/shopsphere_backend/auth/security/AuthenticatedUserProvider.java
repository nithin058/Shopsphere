package com.mss.shopsphere_backend.auth.security;

import java.util.Objects;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import com.mss.shopsphere_backend.user.entity.UserRole;

/**
 * Resolves the authenticated principal strictly from Spring Security's {@link SecurityContextHolder}.
 * Centralizes identity extraction and ownership guard checks so controllers and services
 * never trust client-supplied user or vendor IDs.
 */
@Component
public class AuthenticatedUserProvider {

    public CustomUserDetails requireCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            throw new AccessDeniedException("Authentication is required.");
        }
        if (auth.getPrincipal() instanceof CustomUserDetails details) {
            return details;
        }
        throw new AccessDeniedException("Authenticated principal does not carry user identity.");
    }

    public Long currentUserId() {
        return requireCurrentUser().getUserId();
    }

    public Long currentVendorId() {
        return requireCurrentUser().getVendorId();
    }

    public boolean isAdmin() {
        return requireCurrentUser().getRole() == UserRole.ADMIN;
    }

    public boolean isVendor() {
        return requireCurrentUser().getRole() == UserRole.VENDOR;
    }

    public boolean isCustomer() {
        return requireCurrentUser().getRole() == UserRole.CUSTOMER;
    }

    /**
     * Strict customer-only ownership guard (used for shopping cart and checkout).
     * Even ADMIN accounts cannot hijack another customer's cart or place orders on their behalf.
     */
    public void assertOwnsCustomerResource(Long targetUserId) {
        CustomUserDetails current = requireCurrentUser();
        if (current.getRole() != UserRole.CUSTOMER || !Objects.equals(current.getUserId(), targetUserId)) {
            throw new AccessDeniedException("You do not have permission to access this customer resource.");
        }
    }

    /**
     * Ownership guard allowing the owning customer or a platform ADMIN (used for order viewing/support).
     */
    public void assertOwnsUserOrAdmin(Long targetUserId) {
        CustomUserDetails current = requireCurrentUser();
        if (current.getRole() == UserRole.ADMIN) {
            return;
        }
        if (!Objects.equals(current.getUserId(), targetUserId)) {
            throw new AccessDeniedException("You do not have permission to access this user's orders.");
        }
    }

    /**
     * Ensures a VENDOR caller owns the requested vendorId; ADMIN is allowed for platform oversight.
     * Reused in Phase 6 across product, inventory, image, and vendor-order ownership checks.
     */
    public void assertOwnsVendorOrAdmin(Long targetVendorId) {
        CustomUserDetails current = requireCurrentUser();
        if (current.getRole() == UserRole.ADMIN) {
            return;
        }
        if (current.getRole() != UserRole.VENDOR
                || current.getVendorId() == null
                || !Objects.equals(current.getVendorId(), targetVendorId)) {
            throw new AccessDeniedException("You do not have permission to access this vendor resource.");
        }
    }
}
