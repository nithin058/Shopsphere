
package com.mss.shopsphere_backend.cart.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import com.mss.shopsphere_backend.auth.security.AuthenticatedUserProvider;
import com.mss.shopsphere_backend.cart.dto.AddToCartRequest;
import com.mss.shopsphere_backend.cart.dto.CartResponse;
import com.mss.shopsphere_backend.cart.dto.UpdateCartItemRequest;
import com.mss.shopsphere_backend.cart.service.CartService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/users/{userId}/cart")
@PreAuthorize("hasRole('CUSTOMER')")
public class CartController {

    private final CartService cartService;
    private final AuthenticatedUserProvider authUser;

    public CartController(CartService cartService, AuthenticatedUserProvider authUser) {
        this.cartService = cartService;
        this.authUser = authUser;
    }

    // GET CART
    @GetMapping
    public ResponseEntity<CartResponse> getCart(
            @PathVariable Long userId) {
        authUser.assertOwnsCustomerResource(userId);

        return ResponseEntity.ok(
                cartService.getCart(userId)
        );
    }

    // ADD PRODUCT
    @PostMapping("/items")
    public ResponseEntity<CartResponse> addToCart(
            @PathVariable Long userId,
            @Valid @RequestBody AddToCartRequest request) {
        authUser.assertOwnsCustomerResource(userId);

        return ResponseEntity.ok(
                cartService.addToCart(userId, request)
        );
    }

    // UPDATE QUANTITY
    @PutMapping("/items/{itemId}")
    public ResponseEntity<CartResponse> updateCartItem(
            @PathVariable Long userId,
            @PathVariable Long itemId,
            @Valid @RequestBody UpdateCartItemRequest request) {
        authUser.assertOwnsCustomerResource(userId);

        return ResponseEntity.ok(
                cartService.updateCartItem(userId, itemId, request)
        );
    }

    // REMOVE ITEM
    @DeleteMapping("/items/{itemId}")
    public ResponseEntity<CartResponse> removeCartItem(
            @PathVariable Long userId,
            @PathVariable Long itemId) {
        authUser.assertOwnsCustomerResource(userId);

        return ResponseEntity.ok(
                cartService.removeCartItem(userId, itemId)
        );
    }

    // CLEAR CART
    @DeleteMapping
    public ResponseEntity<Void> clearCart(
            @PathVariable Long userId) {
        authUser.assertOwnsCustomerResource(userId);

        cartService.clearCart(userId);

        return ResponseEntity.noContent().build();
    }
}
