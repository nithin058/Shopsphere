package com.mss.shopsphere_backend.auth.config;

import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.mss.shopsphere_backend.user.entity.User;
import com.mss.shopsphere_backend.user.entity.UserRole;
import com.mss.shopsphere_backend.user.repository.UserRepository;

/**
 * Secure, opt-in Admin account provisioning runner.
 * Admin accounts are NEVER created through unrestricted public registration.
 *
 * Enable via:
 *   shopsphere.security.bootstrap-admin.enabled=true
 * and supply ADMIN_BOOTSTRAP_NAME, ADMIN_BOOTSTRAP_EMAIL, and ADMIN_BOOTSTRAP_PASSWORD
 * as environment variables. Idempotent: skips if the email already exists.
 */
@Component
@ConditionalOnProperty(
    name = "shopsphere.security.bootstrap-admin.enabled",
    havingValue = "true",
    matchIfMissing = false
)
public class AdminBootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapRunner.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String fullName;
    private final String email;
    private final String rawPassword;

    public AdminBootstrapRunner(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${shopsphere.security.bootstrap-admin.full-name:}") String fullName,
            @Value("${shopsphere.security.bootstrap-admin.email:}") String email,
            @Value("${shopsphere.security.bootstrap-admin.password:}") String rawPassword) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.fullName = fullName == null ? "" : fullName.trim();
        this.email = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        this.rawPassword = rawPassword == null ? "" : rawPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (fullName.isBlank() || email.isBlank() || rawPassword.length() < 8) {
            log.warn("Admin bootstrap skipped: ADMIN_BOOTSTRAP_NAME, ADMIN_BOOTSTRAP_EMAIL, or strong ADMIN_BOOTSTRAP_PASSWORD not set.");
            return;
        }

        if (userRepository.existsByEmailIgnoreCase(email)) {
            log.info("Admin bootstrap skipped: account already exists for configured email.");
            return;
        }

        User admin = new User();
        admin.setFullName(fullName);
        admin.setEmail(email);
        admin.setPasswordHash(passwordEncoder.encode(rawPassword));
        admin.setRole(UserRole.ADMIN);
        admin.setActive(true);
        userRepository.save(admin);

        log.info("Admin bootstrap completed: id={}, role={}", admin.getId(), admin.getRole());
    }
}
