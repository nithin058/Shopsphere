
package com.mss.shopsphere_backend.product.specification.dto;

import java.util.Map;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

public record ProductSpecificationRequest(

    @NotNull
    @NotEmpty
    Map<String, String> specifications

) {}
