
package com.mss.shopsphere_backend.order.dto;

import java.math.BigDecimal;
import java.util.List;

import com.mss.shopsphere_backend.order.entity.VendorOrderStatus;

public record VendorOrderResponse(
    Long vendorOrderId,
    Long vendorId,
    String vendorName,
    BigDecimal subtotal,
    VendorOrderStatus status,
    List<OrderItemResponse> items
) {}
