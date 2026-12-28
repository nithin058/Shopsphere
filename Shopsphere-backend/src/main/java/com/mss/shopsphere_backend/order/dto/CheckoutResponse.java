
package com.mss.shopsphere_backend.order.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.mss.shopsphere_backend.order.entity.OrderStatus;
import com.mss.shopsphere_backend.order.entity.PaymentStatus;

public record CheckoutResponse(
    Long orderId,
    String orderNumber,
    BigDecimal subtotal,
    BigDecimal shippingFee,
    BigDecimal taxAmount,
    BigDecimal discountAmount,
    BigDecimal totalAmount,
    OrderStatus orderStatus,
    PaymentStatus paymentStatus,
    LocalDateTime createdAt,
    List<VendorOrderResponse> vendorOrders
) {}
