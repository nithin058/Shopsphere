
package com.mss.shopsphere_backend.cart.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record CartResponse(
    Long cartId,
    Long userId,
    List<CartItemResponse> items,
    Integer totalItems,
    BigDecimal subtotal,
    LocalDateTime createdAt
) {}
