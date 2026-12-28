
package com.mss.shopsphere_backend.cart.dto;

import java.math.BigDecimal;

public record CartItemResponse(
    Long id,
    Long productId,
    String productName,
    String sku,
    BigDecimal unitPrice,
    Integer quantity,
    BigDecimal lineTotal
) {}
