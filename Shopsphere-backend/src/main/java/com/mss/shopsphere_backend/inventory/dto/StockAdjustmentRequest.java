
package com.mss.shopsphere_backend.inventory.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record StockAdjustmentRequest(

    @NotNull
    @Positive
    Integer quantity,

    @NotNull
    StockAdjustmentType type

) {}
