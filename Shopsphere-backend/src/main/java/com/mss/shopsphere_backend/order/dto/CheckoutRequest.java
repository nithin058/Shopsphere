
package com.mss.shopsphere_backend.order.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CheckoutRequest(

    @NotBlank(message = "Shipping name is required")
    @Size(max = 100)
    String shippingName,

    @NotBlank(message = "Shipping phone is required")
    @Pattern(
        regexp = "^\\+?[0-9]{10,15}$",
        message = "Enter a valid phone number"
    )
    String shippingPhone,

    @NotBlank(message = "Shipping address is required")
    @Size(max = 500)
    String shippingAddress,

    @NotBlank(message = "Shipping city is required")
    @Size(max = 100)
    String shippingCity,

    @NotBlank(message = "Postal code is required")
    @Pattern(
        regexp = "^[0-9]{6}$",
        message = "Postal code must contain exactly 6 digits"
    )
    String shippingPostalCode

) {}
