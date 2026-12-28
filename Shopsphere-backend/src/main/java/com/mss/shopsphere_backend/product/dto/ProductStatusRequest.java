package com.mss.shopsphere_backend.product.dto;

import com.mss.shopsphere_backend.product.entity.ProductStatus;
import jakarta.validation.constraints.NotNull;

public record ProductStatusRequest(
    @NotNull ProductStatus status
) {}