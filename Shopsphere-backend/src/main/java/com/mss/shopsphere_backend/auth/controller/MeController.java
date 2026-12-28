package com.mss.shopsphere_backend.auth.controller;

import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import com.mss.shopsphere_backend.auth.security.AuthenticatedUserProvider;
import com.mss.shopsphere_backend.cart.dto.AddToCartRequest;
import com.mss.shopsphere_backend.cart.dto.CartResponse;
import com.mss.shopsphere_backend.cart.dto.UpdateCartItemRequest;
import com.mss.shopsphere_backend.cart.service.CartService;
import com.mss.shopsphere_backend.order.dto.CheckoutRequest;
import com.mss.shopsphere_backend.order.dto.CheckoutResponse;
import com.mss.shopsphere_backend.order.service.CheckoutService;
import com.mss.shopsphere_backend.order.service.OrderService;

import jakarta.validation.Valid;

/**
 * Identity-derived customer self-service endpoints (/api/v1/me/**).
 * Derives userId strictly from SecurityContext — clients never pass a userId parameter.
 * Reuses existing CartService, CheckoutService, and OrderService without duplicating logic.
 */
@RestController
@RequestMapping("/api/v1/me")
@PreAuthorize("hasRole('CUSTOMER')")
public class MeController {

    private final AuthenticatedUserProvider authUser;
    private final CartService cartService;
    private final CheckoutService checkoutService;
    private final OrderService orderService;

    public MeController(
            AuthenticatedUserProvider authUser,
            CartService cartService,
            CheckoutService checkoutService,
            OrderService orderService) {
        this.authUser = authUser;
        this.cartService = cartService;
        this.checkoutService = checkoutService;
        this.orderService = orderService;
    }

    @GetMapping("/cart")
    public ResponseEntity<CartResponse> getMyCart() {
        return ResponseEntity.ok(cartService.getCart(authUser.currentUserId()));
    }

    @PostMapping("/cart/items")
    public ResponseEntity<CartResponse> addToMyCart(
            @Valid @RequestBody AddToCartRequest request) {
        return ResponseEntity.ok(cartService.addToCart(authUser.currentUserId(), request));
    }

    @PutMapping("/cart/items/{itemId}")
    public ResponseEntity<CartResponse> updateMyCartItem(
            @PathVariable Long itemId,
            @Valid @RequestBody UpdateCartItemRequest request) {
        return ResponseEntity.ok(cartService.updateCartItem(authUser.currentUserId(), itemId, request));
    }

    @DeleteMapping("/cart/items/{itemId}")
    public ResponseEntity<CartResponse> removeMyCartItem(@PathVariable Long itemId) {
        return ResponseEntity.ok(cartService.removeCartItem(authUser.currentUserId(), itemId));
    }

    @DeleteMapping("/cart")
    public ResponseEntity<Void> clearMyCart() {
        cartService.clearCart(authUser.currentUserId());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/checkout")
    public ResponseEntity<CheckoutResponse> checkoutMyCart(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody CheckoutRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(checkoutService.checkout(authUser.currentUserId(), idempotencyKey, request));
    }

    @GetMapping("/orders")
    public ResponseEntity<Page<CheckoutResponse>> getMyOrders(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(orderService.getOrderHistory(authUser.currentUserId(), page, size));
    }

    @GetMapping("/orders/{orderId}")
    public ResponseEntity<CheckoutResponse> getMyOrderDetails(@PathVariable Long orderId) {
        return ResponseEntity.ok(orderService.getOrderDetails(authUser.currentUserId(), orderId));
    }

    @PostMapping("/orders/{orderId}/cancel")
    public ResponseEntity<CheckoutResponse> cancelMyOrder(@PathVariable Long orderId) {
        return ResponseEntity.ok(orderService.cancelOrder(authUser.currentUserId(), orderId));
    }
}
