package com.mss.shopsphere_backend.order.controller;

import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import com.mss.shopsphere_backend.auth.security.AuthenticatedUserProvider;
import com.mss.shopsphere_backend.order.dto.CheckoutResponse;
import com.mss.shopsphere_backend.order.service.OrderQueryService;

@RestController
@RequestMapping("/api/v1/users/{userId}/orders")
@PreAuthorize("hasAnyRole('CUSTOMER', 'ADMIN')")
public class OrderQueryController {

    private final OrderQueryService orderQueryService;
    private final AuthenticatedUserProvider authUser;

    public OrderQueryController(OrderQueryService orderQueryService, AuthenticatedUserProvider authUser) {
        this.orderQueryService = orderQueryService;
        this.authUser = authUser;
    }

    // Get customer order history
    @GetMapping
    public ResponseEntity<Page<CheckoutResponse>> getOrderHistory(
            @PathVariable Long userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        authUser.assertOwnsUserOrAdmin(userId);

        return ResponseEntity.ok(
                orderQueryService.getOrderHistory(userId, page, size));
    }

    // Get individual order details
    @GetMapping("/{orderId}")
    public ResponseEntity<CheckoutResponse> getOrderDetails(
            @PathVariable Long userId,
            @PathVariable Long orderId) {
        authUser.assertOwnsUserOrAdmin(userId);

        return ResponseEntity.ok(
                orderQueryService.getOrderDetails(userId, orderId));
    }
}