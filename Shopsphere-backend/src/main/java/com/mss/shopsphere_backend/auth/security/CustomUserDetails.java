package com.mss.shopsphere_backend.auth.security;

import java.util.Collection;
import java.util.List;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import com.mss.shopsphere_backend.user.entity.User;
import com.mss.shopsphere_backend.user.entity.UserRole;

/**
 * Custom Spring Security {@link UserDetails} backed by ShopSphere's {@link User} entity.
 * Carries userId, role, active state, and optional vendorId (for VENDOR accounts)
 * so downstream authorization and ownership checks never need to trust client-supplied IDs.
 */
public class CustomUserDetails implements UserDetails {

    private final Long userId;
    private final String fullName;
    private final String email;
    private final String passwordHash;
    private final UserRole role;
    private final boolean active;
    private final Long vendorId;
    private final List<GrantedAuthority> authorities;

    public CustomUserDetails(User user, Long vendorId) {
        this.userId = user.getId();
        this.fullName = user.getFullName();
        this.email = user.getEmail();
        this.passwordHash = user.getPasswordHash() == null ? "" : user.getPasswordHash();
        this.role = user.getRole();
        this.active = Boolean.TRUE.equals(user.getActive());
        this.vendorId = vendorId;
        this.authorities = List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()));
    }

    public Long getUserId() {
        return userId;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public UserRole getRole() {
        return role;
    }

    public Long getVendorId() {
        return vendorId;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return active;
    }

    @Override
    public String toString() {
        // Deliberately excludes passwordHash
        return "CustomUserDetails{userId=" + userId + ", role=" + role + ", vendorId=" + vendorId + ", active=" + active + "}";
    }
}
