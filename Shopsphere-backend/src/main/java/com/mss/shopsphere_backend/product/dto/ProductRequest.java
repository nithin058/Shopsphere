package com.mss.shopsphere_backend.product.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.*;

public record ProductRequest(

    @NotNull
    @Positive
    Long vendorId,

    @NotNull
    @Positive
    Long categoryId,

    @NotBlank
    @Size(max = 150)
    String name,

    @NotBlank
    @Size(max = 50)
    String sku,

    @Size(max = 1000)
    String description,

    @NotNull
    @DecimalMin(value = "0.01")
    @Digits(integer = 10, fraction = 2)
    BigDecimal price

) {}