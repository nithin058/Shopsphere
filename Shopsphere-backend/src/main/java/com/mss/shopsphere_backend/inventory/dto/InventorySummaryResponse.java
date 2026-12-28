package com.mss.shopsphere_backend.inventory.dto;

import java.time.LocalDateTime;

public record InventorySummaryResponse(
    Long id,
    Long productId,
    String productName,
    String sku,
    Long vendorId,
    String vendorName,
    Long categoryId,
    String categoryName,
    String productStatus,
    Integer availableQuantity,
    Integer lowStockThreshold,
    boolean lowStock,
    boolean outOfStock,
    LocalDateTime updatedAt
) {}
