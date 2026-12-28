package com.mss.shopsphere_backend.product.service;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import com.mss.shopsphere_backend.auth.security.AuthenticatedUserProvider;
import com.mss.shopsphere_backend.product.dto.ProductImageResponse;
import com.mss.shopsphere_backend.product.dto.ProductThumbnailResponse;
import com.mss.shopsphere_backend.product.entity.Product;
import com.mss.shopsphere_backend.product.entity.ProductImage;
import com.mss.shopsphere_backend.product.repository.ProductImageRepository;
import com.mss.shopsphere_backend.product.repository.ProductRepository;

/**
 * Hardened Cloudinary image upload/deletion service (Phase 6 ownership + Phase 9 validation).
 *
 * Security guarantees:
 *  - Verifies vendor ownership BEFORE reading/validating bytes or calling Cloudinary.
 *  - Enforces max images per product (8).
 *  - Validates extension, MIME type, magic-byte signature, and decoded image structure.
 *  - Never trusts client filenames — generates random UUID public_ids under vendor/product folders.
 *  - Cleans up orphaned Cloudinary assets if DB persistence fails.
 *  - Returns DTOs only (never leaks internal Cloudinary public_id or JPA entities).
 */
@Service
public class ProductImageService {

    private static final Logger log = LoggerFactory.getLogger(ProductImageService.class);
    public static final int MAX_IMAGES_PER_PRODUCT = 8;
    private static final List<String> CLOUDINARY_ALLOWED_FORMATS = List.of("jpg", "png", "webp");

    private final Cloudinary cloudinary;
    private final ProductImageRepository productImageRepository;
    private final ProductRepository productRepository;
    private final AuthenticatedUserProvider authUser;
    private final ImageUploadValidator imageUploadValidator;

    public ProductImageService(
            Cloudinary cloudinary,
            ProductImageRepository productImageRepository,
            ProductRepository productRepository,
            AuthenticatedUserProvider authUser,
            ImageUploadValidator imageUploadValidator) {
        this.cloudinary = cloudinary;
        this.productImageRepository = productImageRepository;
        this.productRepository = productRepository;
        this.authUser = authUser;
        this.imageUploadValidator = imageUploadValidator;
    }

    public ProductImageResponse uploadImage(
            Long productId,
            MultipartFile file) throws IOException {

        // 1. Verify product exists & caller owns it BEFORE touching bytes or Cloudinary
        Product product = productRepository.findWithDetailsById(productId)
                .orElseThrow(() -> new ProductNotFoundException(productId));
        authUser.assertOwnsVendorOrAdmin(product.getVendor().getId());

        // 2. Enforce max images per product
        if (productImageRepository.countByProduct_Id(productId) >= MAX_IMAGES_PER_PRODUCT) {
            throw new InvalidImageException(
                "Maximum of " + MAX_IMAGES_PER_PRODUCT + " images allowed per product.");
        }

        // 3. Defense-in-depth validation (size, safe filename, MIME, magic bytes, ImageIO decode)
        ImageUploadValidator.ValidatedImage validated = imageUploadValidator.validate(file);

        // 4. Generate safe random public_id and scoped vendor/product folder (never use client filename)
        String folder = "shopsphere/products/vendor-" + product.getVendor().getId()
            + "/product-" + product.getId();
        String generatedPublicId = UUID.randomUUID().toString().replace("-", "");

        Map<?, ?> uploadResult = cloudinary.uploader().upload(
                validated.bytes(),
                ObjectUtils.asMap(
                        "folder", folder,
                        "public_id", generatedPublicId,
                        "use_filename", false,
                        "unique_filename", false,
                        "overwrite", false,
                        "resource_type", "image",
                        "allowed_formats", CLOUDINARY_ALLOWED_FORMATS
                )
        );

        String imageUrl = (String) uploadResult.get("secure_url");
        String publicId = (String) uploadResult.get("public_id");

        if (imageUrl == null || publicId == null) {
            throw new IllegalStateException("Cloudinary did not return image details.");
        }

        // 5. Persist image metadata in MySQL (compensate/clean up orphan on DB failure)
        ProductImage productImage = new ProductImage();
        productImage.setImageUrl(imageUrl);
        productImage.setCloudinaryPublicId(publicId);
        productImage.setProduct(product);

        try {
            ProductImage saved = productImageRepository.saveAndFlush(productImage);
            log.info("Product image uploaded: productId={}, imageId={}, format={}",
                productId, saved.getId(), validated.format().canonicalExtension());
            return toResponse(saved, productId);
        } catch (RuntimeException databaseException) {
            try {
                cloudinary.uploader().destroy(publicId, ObjectUtils.emptyMap());
                log.warn("Cleaned up orphaned Cloudinary asset after DB failure: productId={}", productId);
            } catch (IOException cleanupException) {
                log.error("Failed to clean up orphaned Cloudinary asset for productId={}: {}",
                    productId, cleanupException.getMessage());
                databaseException.addSuppressed(cleanupException);
            }
            throw databaseException;
        }
    }

    public List<ProductImageResponse> getProductImages(Long productId) {
        productRepository.findById(productId)
                .orElseThrow(() -> new ProductNotFoundException(productId));

        return productImageRepository
                .findAllByProduct_IdOrderByCreatedAtAsc(productId)
                .stream()
                .map(image -> toResponse(image, productId))
                .toList();
    }

    public void deleteProductImage(Long productId, Long imageId) throws IOException {
        // Verify product ownership eagerly BEFORE calling Cloudinary destroy
        Product product = productRepository.findWithDetailsById(productId)
                .orElseThrow(() -> new ProductNotFoundException(productId));
        authUser.assertOwnsVendorOrAdmin(product.getVendor().getId());

        ProductImage image = productImageRepository
                .findByIdAndProduct_Id(imageId, productId)
                .orElseThrow(() -> new IllegalArgumentException("Image not found for this product"));

        Map<?, ?> result = cloudinary.uploader().destroy(
                image.getCloudinaryPublicId(),
                ObjectUtils.emptyMap()
        );

        String deletionStatus = (String) result.get("result");
        if (!"ok".equals(deletionStatus) && !"not found".equals(deletionStatus)) {
            throw new IllegalStateException("Cloudinary image deletion was unsuccessful.");
        }

        productImageRepository.delete(image);
        log.info("Product image deleted: productId={}, imageId={}", productId, imageId);
    }

    public List<ProductThumbnailResponse> getProductThumbnails(List<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            throw new IllegalArgumentException("At least one product ID is required");
        }
        if (productIds.size() > 100) {
            throw new IllegalArgumentException("Maximum 100 product IDs are allowed");
        }

        List<Long> uniqueProductIds = productIds.stream().distinct().toList();
        return productImageRepository.findThumbnailsByProductIds(uniqueProductIds);
    }

    private ProductImageResponse toResponse(ProductImage image, Long productId) {
        return new ProductImageResponse(
                image.getId(),
                productId,
                image.getImageUrl(),
                image.getCreatedAt()
        );
    }
}
