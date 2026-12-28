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
class CustomerOwnershipAndProfileIntegrationTest {

    private static final String PASSWORD = "Phase5@Password1";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private VendorRepository vendorRepository;
    @Autowired private RefreshTokenRepository refreshTokenRepository;
    @Autowired private CartRepository cartRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private User customerA;
    private User customerB;
    private String tokenA;
    private String vendorToken;
    private String adminToken;

    @BeforeEach
    void setUp() throws Exception {
        refreshTokenRepository.deleteAll();
        cartRepository.deleteAll();
        vendorRepository.deleteAll();
        userRepository.deleteAll();

        customerA = saveUser("Alice Customer", "alice@shopsphere.test", UserRole.CUSTOMER);
        customerB = saveUser("Bob Customer", "bob@shopsphere.test", UserRole.CUSTOMER);
        User vendorUser = saveUser("Val Vendor", "val@shopsphere.test", UserRole.VENDOR);
        saveUser("Andy Admin", "andy@shopsphere.test", UserRole.ADMIN);

        Vendor v = new Vendor();
        v.setUser(vendorUser);
        v.setBusinessName("Val Store");
        v.setEmail("val@shopsphere.test");
        v.setPhone("9876543212");
        v.setStatus(VendorStatus.ACTIVE);
        vendorRepository.save(v);

        tokenA = login("alice@shopsphere.test");
        vendorToken = login("val@shopsphere.test");
        adminToken = login("andy@shopsphere.test");
    }

    @Test
    void authMe_returnsSafeProfile_andPatchUpdatesFullNameOnly() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me")
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value("alice@shopsphere.test"))
            .andExpect(jsonPath("$.role").value("CUSTOMER"))
            .andExpect(jsonPath("$.passwordHash").doesNotExist());

        // Attempt to tamper with role, email, and active flag — only fullName must change
        mockMvc.perform(patch("/api/v1/auth/me")
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenA))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "fullName": "Alice Updated",
                      "role": "ADMIN",
                      "email": "hijack@shopsphere.test",
                      "active": false
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.fullName").value("Alice Updated"))
            .andExpect(jsonPath("$.email").value("alice@shopsphere.test"))
            .andExpect(jsonPath("$.role").value("CUSTOMER"))
            .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    void meSelfServiceEndpoints_allowedForCustomer_forbiddenForVendorAndAdmin() throws Exception {
        mockMvc.perform(get("/api/v1/me/cart")
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
            .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/me/orders")
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
            .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/me/cart")
                .header(HttpHeaders.AUTHORIZATION, bearer(vendorToken)))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/me/cart")
                .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/me/orders")
                .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
            .andExpect(status().isForbidden());
    }

    @Test
    void customerA_cannotAccessOrMutateCustomerBCartCheckoutOrOrders() throws Exception {
        // Customer A can access own resources
        mockMvc.perform(get("/api/v1/users/" + customerA.getId() + "/cart")
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
            .andExpect(status().isOk());

        // Customer A is strictly forbidden from Customer B's cart, checkout, and orders
        mockMvc.perform(get("/api/v1/users/" + customerB.getId() + "/cart")
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(delete("/api/v1/users/" + customerB.getId() + "/cart")
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
            .andExpect(status().isForbidden());

        String validCheckoutJson = """
            {
              "shippingName": "Bob Customer",
              "shippingPhone": "9876543210",
              "shippingAddress": "123 Test Street",
              "shippingCity": "Bengaluru",
              "shippingPostalCode": "560001"
            }
            """;

        mockMvc.perform(post("/api/v1/checkout/" + customerB.getId())
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenA))
                .header("Idempotency-Key", "cross-cust-test-key")
                .contentType(MediaType.APPLICATION_JSON)
                .content(validCheckoutJson))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/orders/user/" + customerB.getId())
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/users/" + customerB.getId() + "/orders")
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/orders/999/user/" + customerB.getId() + "/cancel")
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
            .andExpect(status().isForbidden());
    }

    @Test
    void admin_cannotAccessCustomerCartOrCheckout_butCanViewCustomerOrdersForOversight() throws Exception {
        mockMvc.perform(get("/api/v1/users/" + customerA.getId() + "/cart")
                .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
            .andExpect(status().isForbidden());

        String validCheckoutJson = """
            {
              "shippingName": "Alice Customer",
              "shippingPhone": "9876543210",
              "shippingAddress": "123 Test Street",
              "shippingCity": "Bengaluru",
              "shippingPostalCode": "560001"
            }
            """;

        mockMvc.perform(post("/api/v1/checkout/" + customerA.getId())
                .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                .header("Idempotency-Key", "admin-hijack-key")
                .contentType(MediaType.APPLICATION_JSON)
                .content(validCheckoutJson))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/orders/user/" + customerA.getId())
                .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
            .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/users/" + customerA.getId() + "/orders")
                .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
            .andExpect(status().isOk());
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
    private String login(String email) throws Exception {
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
