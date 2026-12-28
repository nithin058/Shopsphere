
package com.mss.shopsphere_backend.order.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;

import com.mss.shopsphere_backend.auth.security.AuthenticatedUserProvider;
import com.mss.shopsphere_backend.order.dto.CheckoutRequest;
import com.mss.shopsphere_backend.order.dto.CheckoutResponse;
import com.mss.shopsphere_backend.order.service.CheckoutService;

@RestController
@RequestMapping("/api/v1/checkout")
@PreAuthorize("hasRole('CUSTOMER')")
public class CheckoutController {

    private final CheckoutService checkoutService;
    private final AuthenticatedUserProvider authUser;

    public CheckoutController(CheckoutService checkoutService, AuthenticatedUserProvider authUser) {
        this.checkoutService = checkoutService;
        this.authUser = authUser;
    }

    @PostMapping("/{userId}")
    public ResponseEntity<CheckoutResponse> checkout(
            @PathVariable Long userId,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody CheckoutRequest request) {
        authUser.assertOwnsCustomerResource(userId);

        CheckoutResponse response = checkoutService.checkout(
                userId,
                idempotencyKey,
                request
        );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }
}
