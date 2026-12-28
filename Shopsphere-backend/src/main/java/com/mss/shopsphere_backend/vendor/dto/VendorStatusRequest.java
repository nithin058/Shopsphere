
package com.mss.shopsphere_backend.vendor.dto;

import com.mss.shopsphere_backend.vendor.entity.VendorStatus;

import jakarta.validation.constraints.NotNull;

public record VendorStatusRequest(
    @NotNull(message = "Vendor status is required")
    VendorStatus status
) {}
