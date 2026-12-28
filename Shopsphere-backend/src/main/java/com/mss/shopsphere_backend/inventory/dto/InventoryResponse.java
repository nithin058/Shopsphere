
package com.mss.shopsphere_backend.inventory.dto;

import java.time.LocalDateTime;

public record InventoryResponse(
    Long id,
    Long productId,
    Integer availableQuantity,
    Integer lowStockThreshold,
    boolean lowStock,
    LocalDateTime createdAt,
    LocalDateTime updatedAt
) {}
