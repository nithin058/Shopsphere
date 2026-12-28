
package com.mss.shopsphere_backend.order.dto;

import java.math.BigDecimal;

public record OrderItemResponse(
    Long orderItemId,
    Long productId,
    String productName,
    String sku,
    BigDecimal unitPrice,
    Integer quantity,
    BigDecimal lineTotal
) {}
