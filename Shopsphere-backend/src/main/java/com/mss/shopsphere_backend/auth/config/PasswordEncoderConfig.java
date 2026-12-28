package com.mss.shopsphere_backend.auth.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Provides the BCrypt password encoder used across registration, login,
 * admin provisioning, and future password-reset workflows.
 *
 * Cost factor 12 provides strong brute-force resistance while staying
 * responsive on modern server CPUs (~200-300 ms per hash/verify).
 */
@Configuration
public class PasswordEncoderConfig {

    public static final int BCRYPT_STRENGTH = 12;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(BCRYPT_STRENGTH);
    }
}
