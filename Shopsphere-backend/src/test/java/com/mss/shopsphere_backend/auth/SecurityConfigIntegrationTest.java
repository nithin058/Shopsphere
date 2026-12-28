package com.mss.shopsphere_backend.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.mss.shopsphere_backend.auth.security.CustomUserDetails;
import com.mss.shopsphere_backend.auth.security.CustomUserDetailsService;
import com.mss.shopsphere_backend.user.entity.User;
import com.mss.shopsphere_backend.user.entity.UserRole;
import com.mss.shopsphere_backend.user.repository.UserRepository;
import com.mss.shopsphere_backend.vendor.entity.Vendor;
import com.mss.shopsphere_backend.vendor.entity.VendorStatus;
import com.mss.shopsphere_backend.vendor.repository.VendorRepository;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityConfigIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CustomUserDetailsService userDetailsService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private VendorRepository vendorRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void publicStorefrontAndHealthEndpoints_areAccessibleWithoutAuthAndSetSecurityHeaders() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/products"))
            .andExpect(status().isOk())
            .andExpect(header().string("X-Content-Type-Options", "nosniff"))
            .andExpect(header().string("X-Frame-Options", "DENY"))
            .andExpect(header().exists("Referrer-Policy"))
            .andReturn();

        // Stateless API: must not create an HTTP session cookie
        assertThat(result.getResponse().getHeader("Set-Cookie")).isNull();

        mockMvc.perform(get("/api/v1/categories")).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/vendors")).andExpect(status().isOk());
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mockMvc.perform(get("/actuator/info")).andExpect(status().isOk());
    }

    @Test
    void corsPreflight_allowsAngularOrigin() throws Exception {
        mockMvc.perform(options("/api/v1/products")
                .header("Origin", "http://localhost:4200")
                .header("Access-Control-Request-Method", "GET"))
            .andExpect(status().isOk())
            .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:4200"));
    }

    @Test
    void protectedEndpoints_returnRfc7807Json401WhenUnauthenticated() throws Exception {
        mockMvc.perform(get("/api/v1/admin/dashboard"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.status").value(401))
            .andExpect(jsonPath("$.title").value("Unauthorized"));

        mockMvc.perform(get("/api/v1/users/1/cart"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(get("/api/v1/orders/user/1"))
            .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/admin/outbox"))
            .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/products")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "admin@shopsphere.test", roles = "ADMIN")
    void authenticatedRequest_passesPhase2SecurityFilterChain() throws Exception {
        // /api/v1/admin/outbox uses derived JPA (H2-compatible); /api/v1/admin/dashboard uses MySQL DATE_FORMAT()
        mockMvc.perform(get("/api/v1/admin/outbox"))
            .andExpect(status().isOk());
    }

    @Test
    void customUserDetailsService_mapsRoleAndVendorIdWithoutExposingHash() {
        String email = "vendor-sec@shopsphere.test";
        vendorRepository.deleteAll();
        userRepository.findByEmailIgnoreCase(email).ifPresent(userRepository::delete);

        User user = new User();
        user.setFullName("Sec Vendor");
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode("Vendor@Strong1"));
        user.setRole(UserRole.VENDOR);
        user.setActive(true);
        User savedUser = userRepository.save(user);

        Vendor vendor = new Vendor();
        vendor.setUser(savedUser);
        vendor.setBusinessName("Secure Store");
        vendor.setEmail(email);
        vendor.setPhone("9876543211");
        vendor.setStatus(VendorStatus.ACTIVE);
        Vendor savedVendor = vendorRepository.save(vendor);

        UserDetails loaded = userDetailsService.loadUserByUsername(email.toUpperCase());
        assertThat(loaded).isInstanceOf(CustomUserDetails.class);

        CustomUserDetails details = (CustomUserDetails) loaded;
        assertThat(details.getUserId()).isEqualTo(savedUser.getId());
        assertThat(details.getVendorId()).isEqualTo(savedVendor.getId());
        assertThat(details.getAuthorities())
            .extracting(a -> a.getAuthority())
            .containsExactly("ROLE_VENDOR");
        assertThat(details.toString()).doesNotContain("$2a$");
    }
}
