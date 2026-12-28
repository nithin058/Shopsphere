
package com.mss.shopsphere_backend.order.controller;

import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import com.mss.shopsphere_backend.auth.security.AuthenticatedUserProvider;
import com.mss.shopsphere_backend.order.dto.CheckoutResponse;
import com.mss.shopsphere_backend.order.service.OrderService;

@RestController
@RequestMapping("/api/v1/orders")
@PreAuthorize("hasAnyRole('CUSTOMER', 'ADMIN')")
public class OrderController {

    private final OrderService orderService;
    private final AuthenticatedUserProvider authUser;

    public OrderController(OrderService orderService, AuthenticatedUserProvider authUser) {
        this.orderService = orderService;
        this.authUser = authUser;
    }

    // Customer order history
    @GetMapping("/user/{userId}")
    public ResponseEntity<Page<CheckoutResponse>> getOrderHistory(
            @PathVariable Long userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        authUser.assertOwnsUserOrAdmin(userId);

        return ResponseEntity.ok(
                orderService.getOrderHistory(userId, page, size)
        );
    }

    // Individual order details
    @GetMapping("/{orderId}/user/{userId}")
    public ResponseEntity<CheckoutResponse> getOrderDetails(
            @PathVariable Long orderId,
            @PathVariable Long userId) {
        authUser.assertOwnsUserOrAdmin(userId);

        return ResponseEntity.ok(
                orderService.getOrderDetails(userId, orderId)
        );
    }

    // Cancel order
    @PostMapping("/{orderId}/user/{userId}/cancel")
    public ResponseEntity<CheckoutResponse> cancelOrder(
            @PathVariable Long orderId,
            @PathVariable Long userId) {
        authUser.assertOwnsUserOrAdmin(userId);

        return ResponseEntity.ok(
                orderService.cancelOrder(userId, orderId)
        );
    }
}
