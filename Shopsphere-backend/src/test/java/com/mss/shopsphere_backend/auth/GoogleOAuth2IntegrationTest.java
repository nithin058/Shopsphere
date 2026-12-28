package com.mss.shopsphere_backend.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import com.mss.shopsphere_backend.auth.repository.RefreshTokenRepository;
import com.mss.shopsphere_backend.auth.security.OAuth2AccountService;
import com.mss.shopsphere_backend.auth.security.OAuth2AuthenticationSuccessHandler;
import com.mss.shopsphere_backend.user.entity.User;
import com.mss.shopsphere_backend.user.entity.UserRole;
import com.mss.shopsphere_backend.user.repository.UserRepository;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class GoogleOAuth2IntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private OAuth2AccountService oAuth2AccountService;
    @Autowired private OAuth2AuthenticationSuccessHandler successHandler;
    @Autowired private UserRepository userRepository;
    @Autowired private RefreshTokenRepository refreshTokenRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @BeforeEach
    @AfterEach
    void cleanUp() {
        refreshTokenRepository.deleteAll();
        userRepository.findByEmailIgnoreCase("google-new@shopsphere.test").ifPresent(userRepository::delete);
        userRepository.findByEmailIgnoreCase("google-link@shopsphere.test").ifPresent(userRepository::delete);
        userRepository.findByEmailIgnoreCase("google-admin@shopsphere.test").ifPresent(userRepository::delete);
        userRepository.findByEmailIgnoreCase("google-disabled@shopsphere.test").ifPresent(userRepository::delete);
    }

    @Test
    void oauth2ProvidersEndpoint_reportsGoogleDisabledGracefullyWithoutKeys() throws Exception {
        mockMvc.perform(get("/api/v1/auth/oauth2/providers"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.google").value(false));
    }

    @Test
    void newVerifiedGoogleUser_provisionsCustomer_andSuccessHandlerRedirectsWithJwtInFragment() throws Exception {
        OAuth2User googleUser = googlePrincipal("g-sub-1001", "google-new@shopsphere.test", true, "Priya Google");

        MockHttpServletRequest req = new MockHttpServletRequest();
        MockHttpServletResponse res = new MockHttpServletResponse();
        successHandler.onAuthenticationSuccess(
            req, res, new TestingAuthenticationToken(googleUser, null, "ROLE_USER"));

        assertThat(res.getStatus()).isEqualTo(302);
        String location = res.getRedirectedUrl();
        assertThat(location).startsWith("http://localhost:4200/auth/callback#");
        // Tokens must be in URL fragment (#), never query string (?)
        assertThat(location).doesNotContain("?access_token=");
        assertThat(location).contains("access_token=");
        assertThat(location).contains("refresh_token=");
        assertThat(location).contains("token_type=Bearer");

        User saved = userRepository.findByEmailIgnoreCase("google-new@shopsphere.test").orElseThrow();
        assertThat(saved.getRole()).isEqualTo(UserRole.CUSTOMER);
        assertThat(saved.getAuthProvider()).isEqualTo("GOOGLE");
        assertThat(saved.getOauthSubject()).isEqualTo("g-sub-1001");
        assertThat(saved.getPasswordHash()).isNull();
        assertThat(refreshTokenRepository.count()).isEqualTo(1);
    }

    @Test
    void unverifiedEmail_andMissingSubject_areRejected() {
        OAuth2User unverified = googlePrincipal("g-sub-unv", "google-new@shopsphere.test", false, "Unverified");
        assertThatThrownBy(() -> oAuth2AccountService.resolveOrCreateGoogleUser(unverified))
            .isInstanceOf(OAuth2AuthenticationException.class)
            .hasMessageContaining("verified");

        OAuth2User missingSub = new DefaultOAuth2User(
            List.of(new SimpleGrantedAuthority("ROLE_USER")),
            Map.of("email", "google-new@shopsphere.test", "email_verified", true),
            "email"
        );
        assertThatThrownBy(() -> oAuth2AccountService.resolveOrCreateGoogleUser(missingSub))
            .isInstanceOf(OAuth2AuthenticationException.class)
            .hasMessageContaining("subject");
    }

    @Test
    void safeAccountLinking_linksCustomer_blocksConflictAdminAndDisabled() {
        // Existing active CUSTOMER links safely when Google email is verified
        User customer = saveUser("Link Customer", "google-link@shopsphere.test", UserRole.CUSTOMER, true);
        User linked = oAuth2AccountService.resolveOrCreateGoogleUser(
            googlePrincipal("g-sub-link-1", "google-link@shopsphere.test", true, "Link Customer"));
        assertThat(linked.getId()).isEqualTo(customer.getId());
        assertThat(linked.getOauthSubject()).isEqualTo("g-sub-link-1");

        // Second different Google sub trying to hijack the same email is blocked
        assertThatThrownBy(() -> oAuth2AccountService.resolveOrCreateGoogleUser(
            googlePrincipal("g-sub-hijack", "google-link@shopsphere.test", true, "Hijacker")))
            .isInstanceOf(OAuth2AuthenticationException.class)
            .hasMessageContaining("different Google account");

        // Privileged ADMIN accounts cannot be auto-linked via OAuth2
        saveUser("Admin", "google-admin@shopsphere.test", UserRole.ADMIN, true);
        assertThatThrownBy(() -> oAuth2AccountService.resolveOrCreateGoogleUser(
            googlePrincipal("g-sub-admin", "google-admin@shopsphere.test", true, "Admin")))
            .isInstanceOf(OAuth2AuthenticationException.class)
            .hasMessageContaining("Admin accounts");

        // Disabled accounts cannot sign in or link via OAuth2
        saveUser("Disabled", "google-disabled@shopsphere.test", UserRole.CUSTOMER, false);
        assertThatThrownBy(() -> oAuth2AccountService.resolveOrCreateGoogleUser(
            googlePrincipal("g-sub-disabled", "google-disabled@shopsphere.test", true, "Disabled")))
            .isInstanceOf(OAuth2AuthenticationException.class)
            .hasMessageContaining("disabled");
    }

    private OAuth2User googlePrincipal(String sub, String email, boolean verified, String name) {
        return new DefaultOAuth2User(
            List.of(new SimpleGrantedAuthority("ROLE_USER")),
            Map.of("sub", sub, "email", email, "email_verified", verified, "name", name),
            "sub"
        );
    }

    private User saveUser(String name, String email, UserRole role, boolean active) {
        User u = new User();
        u.setFullName(name);
        u.setEmail(email);
        u.setPasswordHash(passwordEncoder.encode("Local@Password1"));
        u.setRole(role);
        u.setActive(active);
        return userRepository.saveAndFlush(u);
    }
}
