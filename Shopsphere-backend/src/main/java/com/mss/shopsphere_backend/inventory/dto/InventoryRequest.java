
package com.mss.shopsphere_backend.inventory.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record InventoryRequest(

    @NotNull
    @Min(0)
    Integer availableQuantity,

    @NotNull
    @Min(0)
    Integer lowStockThreshold

) {}
