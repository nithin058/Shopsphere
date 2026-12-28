
package com.mss.shopsphere_backend.product.controller;

import java.io.IOException;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.mss.shopsphere_backend.product.dto.ProductImageResponse;
import com.mss.shopsphere_backend.product.dto.ProductThumbnailResponse;
import com.mss.shopsphere_backend.product.service.ProductImageService;

@RestController
@RequestMapping("/api/v1/products")
public class ProductImageController {

    private final ProductImageService productImageService;

    public ProductImageController(ProductImageService productImageService) {
        this.productImageService = productImageService;
    }

    // Upload product image
    @PostMapping(
            value = "/{productId}/images",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    @PreAuthorize("hasAnyRole('VENDOR', 'ADMIN')")
    public ResponseEntity<ProductImageResponse> uploadImage(
            @PathVariable Long productId,
            @RequestParam("file") MultipartFile file)
            throws IOException {

        // Returns DTO only (never exposes JPA entity or internal Cloudinary public_id)
        ProductImageResponse response = productImageService.uploadImage(productId, file);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // Get all images belonging to a product
    @GetMapping("/{productId}/images")
    public ResponseEntity<List<ProductImageResponse>> getProductImages(
            @PathVariable Long productId) {

        return ResponseEntity.ok(
                productImageService.getProductImages(productId)
        );
    }

    // Get thumbnails for multiple products
    @GetMapping("/thumbnails")
    public ResponseEntity<List<ProductThumbnailResponse>> getProductThumbnails(
            @RequestParam("productIds") List<Long> productIds) {

        return ResponseEntity.ok(
                productImageService.getProductThumbnails(productIds)
        );
    }

    // Delete product image
    @DeleteMapping("/{productId}/images/{imageId}")
    @PreAuthorize("hasAnyRole('VENDOR', 'ADMIN')")
    public ResponseEntity<Void> deleteImage(
            @PathVariable Long productId,
            @PathVariable Long imageId) throws IOException {

        productImageService.deleteProductImage(productId, imageId);

        return ResponseEntity.noContent().build();
    }
}
