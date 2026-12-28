
package com.mss.shopsphere_backend.category.dto;

import java.time.LocalDateTime;

public record CategoryResponse(
    Long id,
    String name,
    String description,
    boolean active,
    LocalDateTime createdAt
) {}
