
package com.mss.shopsphere_backend.vendor.dto;

import java.time.LocalDateTime;

import com.mss.shopsphere_backend.vendor.entity.VendorStatus;

public record VendorResponse(
    Long id,
    String businessName,
    String email,
    String phone,
    String description,
    VendorStatus status,
    LocalDateTime createdAt
) {}
