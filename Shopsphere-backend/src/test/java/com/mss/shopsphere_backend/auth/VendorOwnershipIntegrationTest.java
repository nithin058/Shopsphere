package com.mss.shopsphere_backend.auth;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.cloudinary.Cloudinary;
import com.mss.shopsphere_backend.auth.repository.RefreshTokenRepository;
import com.mss.shopsphere_backend.cart.repository.CartRepository;
import com.mss.shopsphere_backend.category.entity.Category;
import com.mss.shopsphere_backend.category.repository.CategoryRepository;
import com.mss.shopsphere_backend.inventory.entity.Inventory;
import com.mss.shopsphere_backend.inventory.repository.InventoryRepository;
import com.mss.shopsphere_backend.product.entity.Product;
import com.mss.shopsphere_backend.product.entity.ProductImage;
import com.mss.shopsphere_backend.product.entity.ProductStatus;
import com.mss.shopsphere_backend.product.repository.ProductImageRepository;
import com.mss.shopsphere_backend.product.repository.ProductRepository;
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
class VendorOwnershipIntegrationTest {

    private static final String PASSWORD = "Phase6@Password1";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private VendorRepository vendorRepository;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private ProductImageRepository productImageRepository;
    @Autowired private InventoryRepository inventoryRepository;
    @Autowired private RefreshTokenRepository refreshTokenRepository;
    @Autowired private CartRepository cartRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @MockitoBean
    private Cloudinary cloudinary;

    private Vendor vendorA;
    private Vendor vendorB;
    private Category category;
    private Product productA;
    private Product productB;
    private ProductImage imageB;
    private String tokenA;
    private String adminToken;

    @BeforeEach
    void setUp() throws Exception {
        refreshTokenRepository.deleteAll();
        cartRepository.deleteAll();
        productImageRepository.deleteAll();
        inventoryRepository.deleteAll();
        productRepository.deleteAll();
        vendorRepository.deleteAll();
        categoryRepository.deleteAll();
        userRepository.deleteAll();

        User userA = saveUser("Vendor A", "vendora@shopsphere.test", UserRole.VENDOR);
        User userB = saveUser("Vendor B", "vendorb@shopsphere.test", UserRole.VENDOR);
        saveUser("Admin User", "admin6@shopsphere.test", UserRole.ADMIN);

        vendorA = saveVendor(userA, "Store A", "vendora@shopsphere.test", "9876500001");
        vendorB = saveVendor(userB, "Store B", "vendorb@shopsphere.test", "9876500002");

        Category c = new Category();
        c.setName("Electronics P6");
        c.setDescription("Phase 6 category");
        c.setActive(true);
        category = categoryRepository.save(c);

        productA = saveProduct(vendorA, "Product A", "P6-SKU-A");
        productB = saveProduct(vendorB, "Product B", "P6-SKU-B");

        ProductImage img = new ProductImage();
        img.setProduct(productB);
        img.setImageUrl("https://res.cloudinary.com/demo/image/upload/b.jpg");
        img.setCloudinaryPublicId("shopsphere/products/b");
        imageB = productImageRepository.save(img);

        tokenA = login("vendora@shopsphere.test");
        adminToken = login("admin6@shopsphere.test");
    }

    @Test
    void vendorA_cannotCreateUpdateStatusDeleteOrReassignVendorBProducts() throws Exception {
        // Creating under own vendorId succeeds
        mockMvc.perform(post("/api/v1/products")
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenA))
                .contentType(MediaType.APPLICATION_JSON)
                .content(productJson(vendorA.getId(), "P6-NEW-A", "Own Product")))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.vendorId").value(vendorA.getId()));

        // Creating under Vendor B's vendorId is forbidden
        mockMvc.perform(post("/api/v1/products")
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenA))
                .contentType(MediaType.APPLICATION_JSON)
                .content(productJson(vendorB.getId(), "P6-SPOOF", "Spoofed")))
            .andExpect(status().isForbidden());

        // Updating Vendor B's product is forbidden
        mockMvc.perform(put("/api/v1/products/" + productB.getId())
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenA))
                .contentType(MediaType.APPLICATION_JSON)
                .content(productJson(vendorB.getId(), "P6-SKU-B", "Hijacked")))
            .andExpect(status().isForbidden());

        // Reassigning own product to Vendor B is forbidden
        mockMvc.perform(put("/api/v1/products/" + productA.getId())
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenA))
                .contentType(MediaType.APPLICATION_JSON)
                .content(productJson(vendorB.getId(), "P6-SKU-A", "Transferred")))
            .andExpect(status().isForbidden());

        // Status change & delete on Vendor B's product are forbidden
        mockMvc.perform(patch("/api/v1/products/" + productB.getId() + "/status")
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenA))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"INACTIVE\"}"))
            .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/v1/products/" + productB.getId())
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
            .andExpect(status().isForbidden());

        // Updating own product & status succeeds
        mockMvc.perform(put("/api/v1/products/" + productA.getId())
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenA))
                .contentType(MediaType.APPLICATION_JSON)
                .content(productJson(vendorA.getId(), "P6-SKU-A", "Updated A")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Updated A"));

        mockMvc.perform(patch("/api/v1/products/" + productA.getId() + "/status")
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenA))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"ACTIVE\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void vendorA_inventoryIsScopedAndCannotModifyVendorBStock() throws Exception {
        // Without vendorId param, Vendor A sees ONLY Vendor A's inventory
        mockMvc.perform(get("/api/v1/inventory")
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].vendorId").value(vendorA.getId()));

        // Passing Vendor B's vendorId is forbidden
        mockMvc.perform(get("/api/v1/inventory")
                .param("vendorId", vendorB.getId().toString())
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
            .andExpect(status().isForbidden());

        // Modifying Vendor B's stock is forbidden
        mockMvc.perform(put("/api/v1/inventory/products/" + productB.getId() + "/stock")
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenA))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"availableQuantity\":999,\"lowStockThreshold\":5}"))
            .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/v1/inventory/products/" + productB.getId() + "/stock")
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenA))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"quantity\":5,\"type\":\"DECREASE\"}"))
            .andExpect(status().isForbidden());

        // Adjusting own product's stock succeeds
        mockMvc.perform(patch("/api/v1/inventory/products/" + productA.getId() + "/stock")
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenA))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"quantity\":5,\"type\":\"INCREASE\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.availableQuantity").value(15));
    }

    @Test
    void vendorA_cannotUploadOrDeleteImagesOnVendorBProduct_withoutCallingCloudinary() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
            "file", "hack.jpg", "image/jpeg", new byte[] { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x00 });

        mockMvc.perform(multipart("/api/v1/products/" + productB.getId() + "/images")
                .file(file)
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
            .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/v1/products/" + productB.getId() + "/images/" + imageB.getId())
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
            .andExpect(status().isForbidden());

        // Crucially, Cloudinary must never have been called for unauthorized requests
        verifyNoInteractions(cloudinary);
    }

    @Test
    void vendorA_cannotEditVendorBProfileOrReadVendorBOrdersAndDashboard() throws Exception {
        String vendorUpdate = """
            {
              "businessName": "Hijacked Store",
              "email": "vendorb@shopsphere.test",
              "phone": "9876500002",
              "description": "Nope"
            }
            """;

        mockMvc.perform(put("/api/v1/vendors/" + vendorB.getId())
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenA))
                .contentType(MediaType.APPLICATION_JSON)
                .content(vendorUpdate))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/vendors/" + vendorB.getId() + "/orders")
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/vendors/" + vendorB.getId() + "/dashboard")
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
            .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/v1/vendors/" + vendorB.getId() + "/orders/1/status")
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenA))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"ACCEPTED\"}"))
            .andExpect(status().isForbidden());

        // Own profile update & orders succeed
        String ownUpdate = """
            {
              "businessName": "Store A Updated",
              "email": "vendora@shopsphere.test",
              "phone": "9876500001",
              "description": "Legit update"
            }
            """;

        mockMvc.perform(put("/api/v1/vendors/" + vendorA.getId())
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenA))
                .contentType(MediaType.APPLICATION_JSON)
                .content(ownUpdate))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.businessName").value("Store A Updated"));

        mockMvc.perform(get("/api/v1/vendors/" + vendorA.getId() + "/orders")
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
            .andExpect(status().isOk());
    }

    @Test
    void admin_retainsPlatformWideAccessAcrossBothVendors() throws Exception {
        mockMvc.perform(get("/api/v1/inventory")
                .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2));

        mockMvc.perform(patch("/api/v1/products/" + productB.getId() + "/status")
                .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"ACTIVE\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("ACTIVE"));

        mockMvc.perform(get("/api/v1/vendors/" + vendorB.getId() + "/orders")
                .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
            .andExpect(status().isOk());
    }

    private String productJson(Long vendorId, String sku, String name) throws Exception {
        return objectMapper.writeValueAsString(Map.of(
            "vendorId", vendorId,
            "categoryId", category.getId(),
            "name", name,
            "sku", sku,
            "description", "Phase 6 test product",
            "price", new BigDecimal("499.00")
        ));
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

    private Vendor saveVendor(User owner, String name, String email, String phone) {
        Vendor v = new Vendor();
        v.setUser(owner);
        v.setBusinessName(name);
        v.setEmail(email);
        v.setPhone(phone);
        v.setStatus(VendorStatus.ACTIVE);
        return vendorRepository.save(v);
    }

    private Product saveProduct(Vendor vendor, String name, String sku) {
        Product p = new Product();
        p.setVendor(vendor);
        p.setCategory(category);
        p.setName(name);
        p.setSku(sku);
        p.setDescription("Test desc");
        p.setPrice(new BigDecimal("199.00"));
        p.setStatus(ProductStatus.ACTIVE);
        Product saved = productRepository.save(p);

        Inventory inv = new Inventory();
        inv.setProduct(saved);
        inv.setAvailableQuantity(10);
        inv.setLowStockThreshold(5);
        inventoryRepository.save(inv);

        return saved;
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
