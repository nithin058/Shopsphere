package com.mss.shopsphere_backend.auth.security;

import java.util.Locale;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mss.shopsphere_backend.user.entity.User;
import com.mss.shopsphere_backend.user.entity.UserRole;
import com.mss.shopsphere_backend.user.repository.UserRepository;

/**
 * Safely resolves or provisions a ShopSphere {@link User} from a verified Google OAuth2 identity.
 *
 * Security rules:
 *  - Never trusts frontend-supplied email; reads attributes strictly from Google's verified OAuth2User.
 *  - Requires non-blank immutable Google {@code sub} and {@code email_verified == true}.
 *  - Blocks automatic account linking onto privileged ADMIN accounts.
 *  - Blocks linking if an account is already bound to a different Google subject ID.
 *  - Blocks login for disabled accounts.
 *  - Auto-provisioned accounts always receive the least-privileged CUSTOMER role.
 */
@Service
public class OAuth2AccountService {

    private static final Logger log = LoggerFactory.getLogger(OAuth2AccountService.class);
    public static final String PROVIDER_GOOGLE = "GOOGLE";
    public static final String PROVIDER_LOCAL = "LOCAL";

    private final UserRepository userRepository;

    public OAuth2AccountService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional
    public User resolveOrCreateGoogleUser(OAuth2User oauth2User) {
        String subject = asTrimmedString(oauth2User.getAttribute("sub"));
        String rawEmail = asTrimmedString(oauth2User.getAttribute("email"));
        Object emailVerifiedAttr = oauth2User.getAttribute("email_verified");
        boolean emailVerified = Boolean.TRUE.equals(emailVerifiedAttr)
            || "true".equalsIgnoreCase(String.valueOf(emailVerifiedAttr));
        String fullName = asTrimmedString(oauth2User.getAttribute("name"));

        if (subject == null || subject.isBlank()) {
            throw oauthError("missing_subject", "Google identity is missing a subject identifier.");
        }
        if (rawEmail == null || rawEmail.isBlank() || !emailVerified) {
            throw oauthError("unverified_email", "A verified Google email address is required.");
        }

        String email = rawEmail.toLowerCase(Locale.ROOT);

        // 1. Primary lookup by immutable Google subject ID
        Optional<User> bySubject = userRepository.findByOauthSubject(subject);
        if (bySubject.isPresent()) {
            User existing = bySubject.get();
            if (!Boolean.TRUE.equals(existing.getActive())) {
                log.warn("Blocked OAuth2 login for disabled account: userId={}", existing.getId());
                throw oauthError("account_disabled", "Your account has been disabled.");
            }
            return existing;
        }

        // 2. Fallback lookup by verified email for safe account linking
        Optional<User> byEmail = userRepository.findByEmailIgnoreCase(email);
        if (byEmail.isPresent()) {
            User existing = byEmail.get();

            if (!Boolean.TRUE.equals(existing.getActive())) {
                log.warn("Blocked OAuth2 linking for disabled account: userId={}", existing.getId());
                throw oauthError("account_disabled", "Your account has been disabled.");
            }

            if (existing.getRole() == UserRole.ADMIN) {
                log.warn("Blocked automatic OAuth2 linking onto ADMIN account: userId={}", existing.getId());
                throw oauthError("admin_link_blocked", "Admin accounts cannot be auto-linked via OAuth2.");
            }

            if (existing.getOauthSubject() != null && !existing.getOauthSubject().equals(subject)) {
                log.warn("Blocked conflicting OAuth2 subject link attempt: userId={}", existing.getId());
                throw oauthError("account_conflict", "This email is already linked to a different Google account.");
            }

            existing.setOauthSubject(subject);
            User linked = userRepository.saveAndFlush(existing);
            log.info("Safely linked Google OAuth2 subject to existing account: userId={}", linked.getId());
            return linked;
        }

        // 3. Provision a brand-new least-privileged CUSTOMER account
        User created = new User();
        created.setFullName(resolveDisplayName(fullName, email));
        created.setEmail(email);
        created.setPasswordHash(null); // OAuth2-only until user optionally sets password via recovery
        created.setRole(UserRole.CUSTOMER);
        created.setAuthProvider(PROVIDER_GOOGLE);
        created.setOauthSubject(subject);
        created.setActive(true);

        try {
            User saved = userRepository.saveAndFlush(created);
            log.info("Provisioned new Google OAuth2 customer: userId={}, role={}", saved.getId(), saved.getRole());
            return saved;
        } catch (DataIntegrityViolationException ex) {
            // Concurrent first-time OAuth2 login race condition: reload existing user safely
            return userRepository.findByOauthSubject(subject)
                .orElseThrow(() -> oauthError("account_conflict", "Could not complete Google sign-in."));
        }
    }

    private String resolveDisplayName(String name, String email) {
        if (name != null && !name.isBlank()) {
            return name.length() > 100 ? name.substring(0, 100) : name;
        }
        String local = email.contains("@") ? email.substring(0, email.indexOf('@')) : email;
        return local.length() > 100 ? local.substring(0, 100) : local;
    }

    private String asTrimmedString(Object value) {
        return value instanceof String s ? s.trim() : null;
    }

    private OAuth2AuthenticationException oauthError(String code, String message) {
        return new OAuth2AuthenticationException(new OAuth2Error(code, message, null), message);
    }
}
