package com.mss.shopsphere_backend.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.mss.shopsphere_backend.auth.repository.RefreshTokenRepository;
import com.mss.shopsphere_backend.cart.repository.CartRepository;
import com.mss.shopsphere_backend.category.repository.CategoryRepository;
import com.mss.shopsphere_backend.user.entity.User;
import com.mss.shopsphere_backend.user.entity.UserRole;
import com.mss.shopsphere_backend.user.repository.UserRepository;
import com.mss.shopsphere_backend.vendor.entity.Vendor;
import com.mss.shopsphere_backend.vendor.entity.VendorStatus;
import com.mss.shopsphere_backend.vendor.repository.VendorRepository;

import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RbacAuthorizationIntegrationTest {

    private static final String PASSWORD = "RoleTest@Password1";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private VendorRepository vendorRepository;
    @Autowired private RefreshTokenRepository refreshTokenRepository;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private CartRepository cartRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private User customer;
    private Vendor vendor;
    private String customerToken;
    private String vendorToken;
    private String adminToken;

    @BeforeEach
    void setUp() throws Exception {
        refreshTokenRepository.deleteAll();
        cartRepository.deleteAll();
        vendorRepository.deleteAll();
        userRepository.deleteAll();
        categoryRepository.deleteAll();

        customer = saveUser("Customer One", "rbac-customer@shopsphere.test", UserRole.CUSTOMER);
        User vendorUser = saveUser("Vendor One", "rbac-vendor@shopsphere.test", UserRole.VENDOR);
        saveUser("Admin One", "rbac-admin@shopsphere.test", UserRole.ADMIN);

        Vendor v = new Vendor();
        v.setUser(vendorUser);
        v.setBusinessName("RBAC Vendor Store");
        v.setEmail("rbac-vendor@shopsphere.test");
        v.setPhone("9876543210");
        v.setStatus(VendorStatus.ACTIVE);
        vendor = vendorRepository.save(v);

        customerToken = loginAndGetAccessToken("rbac-customer@shopsphere.test");
        vendorToken = loginAndGetAccessToken("rbac-vendor@shopsphere.test");
        adminToken = loginAndGetAccessToken("rbac-admin@shopsphere.test");
    }

    @Test
    void customerRole_allowedShopping_forbiddenAdminAndVendorEndpoints() throws Exception {
        // Allowed
        mockMvc.perform(get("/api/v1/users/" + customer.getId() + "/cart")
                .header(HttpHeaders.AUTHORIZATION, bearer(customerToken)))
            .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/orders/user/" + customer.getId())
                .header(HttpHeaders.AUTHORIZATION, bearer(customerToken)))
            .andExpect(status().isOk());

        // Forbidden ADMIN endpoints
        assertForbidden("GET", "/api/v1/admin/outbox", customerToken, null);
        assertForbidden("GET", "/api/v1/admin/orders", customerToken, null);
        assertForbidden("GET", "/api/v1/users", customerToken, null);
        assertForbidden("POST", "/api/v1/categories", customerToken, "{\"name\":\"Blocked\",\"description\":\"No\"}");
        assertForbidden("POST", "/api/v1/vendors", customerToken, "{}");
        assertForbidden("GET", "/actuator/metrics", customerToken, null);

        // Forbidden VENDOR endpoints
        assertForbidden("POST", "/api/v1/products", customerToken, "{}");
        assertForbidden("GET", "/api/v1/inventory", customerToken, null);
        assertForbidden("GET", "/api/v1/vendors/" + vendor.getId() + "/orders", customerToken, null);
    }

    @Test
    void vendorRole_allowedCatalogAndVendorEndpoints_forbiddenAdminAndCartEndpoints() throws Exception {
        // Allowed
        mockMvc.perform(get("/api/v1/inventory")
                .header(HttpHeaders.AUTHORIZATION, bearer(vendorToken)))
            .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/vendors/" + vendor.getId() + "/orders")
                .header(HttpHeaders.AUTHORIZATION, bearer(vendorToken)))
            .andExpect(status().isOk());

        // Forbidden ADMIN endpoints
        assertForbidden("GET", "/api/v1/admin/outbox", vendorToken, null);
        assertForbidden("GET", "/api/v1/admin/orders", vendorToken, null);
        assertForbidden("GET", "/api/v1/users", vendorToken, null);
        assertForbidden("POST", "/api/v1/categories", vendorToken, "{\"name\":\"Blocked\",\"description\":\"No\"}");
        assertForbidden("POST", "/api/v1/vendors", vendorToken, "{}");
        assertForbidden("PATCH", "/api/v1/vendors/" + vendor.getId() + "/status", vendorToken, "{\"status\":\"SUSPENDED\"}");
        assertForbidden("DELETE", "/api/v1/vendors/" + vendor.getId(), vendorToken, null);
        assertForbidden("GET", "/actuator/metrics", vendorToken, null);

        // Forbidden CUSTOMER endpoints
        assertForbidden("GET", "/api/v1/users/" + customer.getId() + "/cart", vendorToken, null);
        assertForbidden("GET", "/api/v1/orders/user/" + customer.getId(), vendorToken, null);
    }

    @Test
    void adminRole_allowedPlatformAdministration() throws Exception {
        mockMvc.perform(get("/api/v1/admin/outbox")
                .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
            .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/admin/orders")
                .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
            .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/users")
                .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
            .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/inventory")
                .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
            .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/categories")
                .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "name", "RBAC Electronics",
                    "description", "Created by ADMIN",
                    "active", true
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.name").value("RBAC Electronics"));
    }

    @Test
    void selfRegisteredUserAttemptingAdminRole_cannotAccessAdminApis() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register/customer")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "fullName": "Escalation Attempt",
                      "email": "escalate@shopsphere.test",
                      "password": "RoleTest@Password1",
                      "role": "ADMIN"
                    }
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.role").value("CUSTOMER"));

        String token = loginAndGetAccessToken("escalate@shopsphere.test");
        assertForbidden("GET", "/api/v1/admin/outbox", token, null);
        assertForbidden("POST", "/api/v1/categories", token, "{\"name\":\"Hacked\",\"description\":\"No\"}");
    }

    private void assertForbidden(String method, String path, String token, String body) throws Exception {
        var req = switch (method) {
            case "GET" -> get(path);
            case "POST" -> post(path).contentType(MediaType.APPLICATION_JSON).content(body == null ? "" : body);
            case "PATCH" -> patch(path).contentType(MediaType.APPLICATION_JSON).content(body == null ? "" : body);
            case "DELETE" -> delete(path);
            default -> throw new IllegalArgumentException(method);
        };

        mockMvc.perform(req.header(HttpHeaders.AUTHORIZATION, bearer(token)))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.status").value(403))
            .andExpect(jsonPath("$.title").value("Forbidden"));
    }

    private User saveUser(String name, String email, UserRole role) {
        User u = new User();
        u.setFullName(name);
        u.setEmail(email);
        u.setPasswordHash(passwordEncoder.encode(PASSWORD));
        u.setRole(role);
        u.setActive(true);
        return userRepository.save(u);
    }

    @SuppressWarnings("unchecked")
    private String loginAndGetAccessToken(String email) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "email", email,
                    "password", PASSWORD
                ))))
            .andExpect(status().isOk())
            .andReturn();

        Map<String, Object> body = objectMapper.readValue(res.getResponse().getContentAsString(), Map.class);
        return (String) body.get("accessToken");
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
