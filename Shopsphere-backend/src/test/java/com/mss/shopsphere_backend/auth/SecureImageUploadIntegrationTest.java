package com.mss.shopsphere_backend.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.util.Map;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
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
import com.cloudinary.Uploader;
import com.mss.shopsphere_backend.auth.repository.RefreshTokenRepository;
import com.mss.shopsphere_backend.cart.repository.CartRepository;
import com.mss.shopsphere_backend.category.entity.Category;
import com.mss.shopsphere_backend.category.repository.CategoryRepository;
import com.mss.shopsphere_backend.inventory.repository.InventoryRepository;
import com.mss.shopsphere_backend.product.entity.Product;
import com.mss.shopsphere_backend.product.entity.ProductImage;
import com.mss.shopsphere_backend.product.entity.ProductStatus;
import com.mss.shopsphere_backend.product.repository.ProductImageRepository;
import com.mss.shopsphere_backend.product.repository.ProductRepository;
import com.mss.shopsphere_backend.product.service.ProductImageService;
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
class SecureImageUploadIntegrationTest {

    private static final String PASSWORD = "Phase9@Password1";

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

    private Uploader mockUploader;
    private Vendor vendorA;
    private Product productA;
    private Product productB;
    private ProductImage imageB;
    private String tokenA;
    private byte[] validJpegBytes;
    private byte[] validPngBytes;

    @BeforeEach
    void setUp() throws Exception {
        reset(cloudinary);
        mockUploader = mock(Uploader.class);
        when(cloudinary.uploader()).thenReturn(mockUploader);

        cleanDb();

        User userA = saveUser("Vendor A P9", "p9-vendora@shopsphere.test", UserRole.VENDOR);
        User userB = saveUser("Vendor B P9", "p9-vendorb@shopsphere.test", UserRole.VENDOR);

        vendorA = saveVendor(userA, "P9 Store A", "p9-vendora@shopsphere.test", "9876900001");
        Vendor vendorB = saveVendor(userB, "P9 Store B", "p9-vendorb@shopsphere.test", "9876900002");

        Category c = new Category();
        c.setName("P9 Category");
        c.setDescription("Phase 9");
        c.setActive(true);
        c = categoryRepository.save(c);

        productA = saveProduct(vendorA, c, "P9 Prod A", "P9-SKU-A");
        productB = saveProduct(vendorB, c, "P9 Prod B", "P9-SKU-B");

        ProductImage img = new ProductImage();
        img.setProduct(productB);
        img.setImageUrl("https://res.cloudinary.com/demo/image/upload/b.jpg");
        img.setCloudinaryPublicId("shopsphere/products/vendor-" + vendorB.getId() + "/product-" + productB.getId() + "/abc");
        imageB = productImageRepository.save(img);

        tokenA = login("p9-vendora@shopsphere.test");
        validJpegBytes = createRealImage("jpg");
        validPngBytes = createRealImage("png");
    }

    @AfterEach
    void tearDown() {
        cleanDb();
    }

    @Test
    @SuppressWarnings("unchecked")
    void validJpegAndPng_uploadWithSafeGeneratedPublicIdAndDtoOnlyResponse() throws Exception {
        when(mockUploader.upload(any(byte[].class), anyMap())).thenReturn(Map.of(
            "secure_url", "https://res.cloudinary.com/demo/image/upload/safe-uuid.jpg",
            "public_id", "shopsphere/products/vendor-" + vendorA.getId() + "/product-" + productA.getId() + "/safeuuid"
        ));

        MockMultipartFile jpeg = new MockMultipartFile(
            "file", "my dangerous name.jpg", "image/jpeg", validJpegBytes);

        mockMvc.perform(multipart("/api/v1/products/" + productA.getId() + "/images")
                .file(jpeg)
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.imageUrl").value("https://res.cloudinary.com/demo/image/upload/safe-uuid.jpg"))
            .andExpect(jsonPath("$.productId").value(productA.getId()))
            .andExpect(jsonPath("$.cloudinaryPublicId").doesNotExist());

        ArgumentCaptor<Map<?, ?>> optionsCaptor = ArgumentCaptor.forClass(Map.class);
        verify(mockUploader).upload(any(byte[].class), optionsCaptor.capture());
        Map<?, ?> opts = optionsCaptor.getValue();
        assertThat(opts.get("folder")).isEqualTo(
            "shopsphere/products/vendor-" + vendorA.getId() + "/product-" + productA.getId());
        assertThat(opts.get("use_filename")).isEqualTo(false);
        assertThat(opts.get("overwrite")).isEqualTo(false);
        assertThat(opts.get("resource_type")).isEqualTo("image");
        assertThat((String) opts.get("public_id")).doesNotContain("dangerous").matches("^[0-9a-f]{32}$");

        // Valid PNG also succeeds (mock returns a distinct Cloudinary public_id)
        when(mockUploader.upload(any(byte[].class), anyMap())).thenReturn(Map.of(
            "secure_url", "https://res.cloudinary.com/demo/image/upload/safe-uuid-2.png",
            "public_id", "shopsphere/products/vendor-" + vendorA.getId() + "/product-" + productA.getId() + "/safeuuid2"
        ));
        MockMultipartFile png = new MockMultipartFile("file", "photo.png", "image/png", validPngBytes);
        mockMvc.perform(multipart("/api/v1/products/" + productA.getId() + "/images")
                .file(png)
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
            .andExpect(status().isCreated());
    }

    @Test
    void fakeExtensionMimeMismatchCorruptedTraversalAndSvg_areRejectedWithoutCallingCloudinary() throws Exception {
        // Fake HTML renamed to .jpg with image/jpeg Content-Type
        uploadExpectBadRequest(new MockMultipartFile(
            "file", "evil.jpg", "image/jpeg", "<script>alert(1)</script>".getBytes()));

        // Real PNG bytes masquerading as .jpg
        uploadExpectBadRequest(new MockMultipartFile(
            "file", "mismatch.jpg", "image/jpeg", validPngBytes));

        // Corrupted JPEG (valid magic bytes, garbage body)
        uploadExpectBadRequest(new MockMultipartFile(
            "file", "corrupt.jpg", "image/jpeg", new byte[] { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x01, 0x02, 0x03 }));

        // SVG disallowed
        uploadExpectBadRequest(new MockMultipartFile(
            "file", "xss.svg", "image/svg+xml", "<svg></svg>".getBytes()));

        // Path traversal filename
        uploadExpectBadRequest(new MockMultipartFile(
            "file", "../../evil.jpg", "image/jpeg", validJpegBytes));

        // Oversized (> 5 MB)
        byte[] tooBig = new byte[(5 * 1024 * 1024) + 1];
        tooBig[0] = (byte) 0xFF;
        tooBig[1] = (byte) 0xD8;
        tooBig[2] = (byte) 0xFF;
        uploadExpectBadRequest(new MockMultipartFile("file", "huge.jpg", "image/jpeg", tooBig));

        verifyNoInteractions(mockUploader);
    }

    @Test
    void exceedingMaxImagesPerProduct_isRejectedWithoutCallingCloudinary() throws Exception {
        for (int i = 0; i < ProductImageService.MAX_IMAGES_PER_PRODUCT; i++) {
            ProductImage img = new ProductImage();
            img.setProduct(productA);
            img.setImageUrl("https://res.cloudinary.com/demo/image/upload/p9-" + i + ".jpg");
            img.setCloudinaryPublicId("shopsphere/products/p9-" + i);
            productImageRepository.save(img);
        }

        uploadExpectBadRequest(new MockMultipartFile("file", "ninth.jpg", "image/jpeg", validJpegBytes));
        verifyNoInteractions(mockUploader);
    }

    @Test
    void unauthorizedVendor_cannotUploadOrDeleteAnotherVendorsImage() throws Exception {
        mockMvc.perform(multipart("/api/v1/products/" + productB.getId() + "/images")
                .file(new MockMultipartFile("file", "ok.jpg", "image/jpeg", validJpegBytes))
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
            .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/v1/products/" + productB.getId() + "/images/" + imageB.getId())
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
            .andExpect(status().isForbidden());

        verifyNoInteractions(mockUploader);
    }

    private void uploadExpectBadRequest(MockMultipartFile file) throws Exception {
        mockMvc.perform(multipart("/api/v1/products/" + productA.getId() + "/images")
                .file(file)
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.title").value("Invalid Image Upload"));
    }

    private byte[] createRealImage(String format) throws Exception {
        BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, format, out);
        return out.toByteArray();
    }

    private void cleanDb() {
        refreshTokenRepository.deleteAll();
        cartRepository.deleteAll();
        productImageRepository.deleteAll();
        inventoryRepository.deleteAll();
        productRepository.deleteAll();
        vendorRepository.deleteAll();
        categoryRepository.deleteAll();
        userRepository.deleteAll();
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

    private Product saveProduct(Vendor vendor, Category category, String name, String sku) {
        Product p = new Product();
        p.setVendor(vendor);
        p.setCategory(category);
        p.setName(name);
        p.setSku(sku);
        p.setDescription("Desc");
        p.setPrice(new BigDecimal("199.00"));
        p.setStatus(ProductStatus.ACTIVE);
        return productRepository.save(p);
    }

    @SuppressWarnings("unchecked")
    private String login(String email) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", email, "password", PASSWORD))))
            .andExpect(status().isOk())
            .andReturn();
        Map<String, Object> body = objectMapper.readValue(res.getResponse().getContentAsString(), Map.class);
        return (String) body.get("accessToken");
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
