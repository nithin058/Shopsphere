
package com.mss.shopsphere_backend.product.dto;

import java.time.LocalDateTime;

public record ProductImageResponse(
        Long id,
        Long productId,
        String imageUrl,
        LocalDateTime createdAt
) {
}
