package com.mss.shopsphere_backend.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import com.mss.shopsphere_backend.auth.config.AdminBootstrapRunner;
import com.mss.shopsphere_backend.auth.repository.RefreshTokenRepository;
import com.mss.shopsphere_backend.cart.repository.CartRepository;
import com.mss.shopsphere_backend.user.entity.User;
import com.mss.shopsphere_backend.user.entity.UserRole;
import com.mss.shopsphere_backend.user.repository.UserRepository;
import com.mss.shopsphere_backend.vendor.entity.Vendor;
import com.mss.shopsphere_backend.vendor.entity.VendorStatus;
import com.mss.shopsphere_backend.vendor.repository.VendorRepository;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private VendorRepository vendorRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private CartRepository cartRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void cleanDatabase() {
        refreshTokenRepository.deleteAll();
        cartRepository.deleteAll();
        vendorRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void registerCustomer_validPayload_hashesPasswordAndForcesCustomerRole() throws Exception {
        String payload = """
            {
              "fullName": "Neha Kapoor",
              "email": "Neha.Kapoor@Example.com",
              "password": "Strong@Password1",
              "role": "ADMIN"
            }
            """;

        mockMvc.perform(post("/api/v1/auth/register/customer")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.email").value("neha.kapoor@example.com"))
            .andExpect(jsonPath("$.role").value("CUSTOMER"))
            .andExpect(jsonPath("$.active").value(true))
            .andExpect(jsonPath("$.passwordHash").doesNotExist())
            .andExpect(jsonPath("$.password").doesNotExist());

        User saved = userRepository.findByEmailIgnoreCase("neha.kapoor@example.com").orElseThrow();
        assertThat(saved.getRole()).isEqualTo(UserRole.CUSTOMER);
        assertThat(saved.getPasswordHash()).isNotEqualTo("Strong@Password1");
        assertThat(saved.getPasswordHash()).startsWith("$2a$12$");
        assertThat(passwordEncoder.matches("Strong@Password1", saved.getPasswordHash())).isTrue();
    }

    @Test
    void registerVendor_validPayload_createsLinkedPendingVendor() throws Exception {
        String payload = """
            {
              "fullName": "Karan Mehta",
              "email": "karan@acmevendor.demo",
              "password": "Vendor@Password9",
              "businessName": "Acme Gadgets",
              "phone": "9876543210",
              "description": "Electronics retailer"
            }
            """;

        mockMvc.perform(post("/api/v1/auth/register/vendor")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.role").value("VENDOR"))
            .andExpect(jsonPath("$.vendorId").isNumber())
            .andExpect(jsonPath("$.vendorStatus").value("PENDING"))
            .andExpect(jsonPath("$.passwordHash").doesNotExist());

        User savedUser = userRepository.findByEmailIgnoreCase("karan@acmevendor.demo").orElseThrow();
        Vendor savedVendor = vendorRepository.findByUser_Id(savedUser.getId()).orElseThrow();
        assertThat(savedVendor.getStatus()).isEqualTo(VendorStatus.PENDING);
        assertThat(savedVendor.getBusinessName()).isEqualTo("Acme Gadgets");
    }

    @Test
    void registerCustomer_duplicateEmail_returnsConflict() throws Exception {
        String payload = """
            {
              "fullName": "Neha Kapoor",
              "email": "dup@example.com",
              "password": "Strong@Password1"
            }
            """;

        mockMvc.perform(post("/api/v1/auth/register/customer")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
            .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/auth/register/customer")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload.replace("dup@", "DUP@")))
            .andExpect(status().isConflict());
    }

    @Test
    void registerCustomer_weakPassword_returnsBadRequest() throws Exception {
        String payload = """
            {
              "fullName": "Weak User",
              "email": "weak@example.com",
              "password": "password"
            }
            """;

        mockMvc.perform(post("/api/v1/auth/register/customer")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.password").exists());
    }

    @Test
    void login_validCredentialsAndNegativeEnumerationProtection() throws Exception {
        String registerPayload = """
            {
              "fullName": "Riya Sen",
              "email": "riya@example.com",
              "password": "Valid@Password1"
            }
            """;

        mockMvc.perform(post("/api/v1/auth/register/customer")
                .contentType(MediaType.APPLICATION_JSON)
                .content(registerPayload))
            .andExpect(status().isCreated());

        // Valid login
        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email": "RIYA@example.com", "password": "Valid@Password1"}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.user.email").value("riya@example.com"))
            .andExpect(jsonPath("$.user.role").value("CUSTOMER"))
            .andExpect(jsonPath("$.user.passwordHash").doesNotExist());

        // Wrong password -> generic 401
        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email": "riya@example.com", "password": "Wrong@Password1"}
                    """))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.detail").value("Invalid email or password."));

        // Unknown email -> exact same generic 401 (no email enumeration)
        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email": "unknown@example.com", "password": "Wrong@Password1"}
                    """))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.detail").value("Invalid email or password."));
    }

    @Test
    void login_disabledAccount_returnsForbiddenAfterPasswordCheck() throws Exception {
        User disabled = new User();
        disabled.setFullName("Disabled User");
        disabled.setEmail("disabled@example.com");
        disabled.setPasswordHash(passwordEncoder.encode("Strong@Password1"));
        disabled.setRole(UserRole.CUSTOMER);
        disabled.setActive(false);
        userRepository.save(disabled);

        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email": "disabled@example.com", "password": "Strong@Password1"}
                    """))
            .andExpect(status().isForbidden());
    }

    @Test
    void adminBootstrapRunner_createsAdminIdempotently() {
        AdminBootstrapRunner runner = new AdminBootstrapRunner(
            userRepository, passwordEncoder, "Platform Admin", "admin@shopsphere.test", "Admin@Strong9");

        runner.run(new DefaultApplicationArguments());
        runner.run(new DefaultApplicationArguments()); // second run must be no-op

        User admin = userRepository.findByEmailIgnoreCase("admin@shopsphere.test").orElseThrow();
        assertThat(admin.getRole()).isEqualTo(UserRole.ADMIN);
        assertThat(passwordEncoder.matches("Admin@Strong9", admin.getPasswordHash())).isTrue();
        assertThat(userRepository.count()).isEqualTo(1);
    }
}
