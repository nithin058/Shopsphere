package com.mss.shopsphere_backend.product.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.mss.shopsphere_backend.product.entity.ProductStatus;

public record ProductResponse(
    Long id,
    Long vendorId,
    String vendorName,
    Long categoryId,
    String categoryName,
    String name,
    String sku,
    String description,
    BigDecimal price,
    ProductStatus status,
    LocalDateTime createdAt,
    LocalDateTime updatedAt
) {}