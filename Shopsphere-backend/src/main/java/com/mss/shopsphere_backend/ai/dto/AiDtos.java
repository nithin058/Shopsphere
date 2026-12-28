package com.mss.shopsphere_backend.ai.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AiDtos {

    private AiDtos() {}

    public record ChatRequest(
        String sessionId,
        @NotBlank @Size(max = 1000) String message,
        Long userId
    ) {}

    public record SuggestedProduct(
        Long id,
        String name,
        String categoryName,
        String vendorName,
        BigDecimal price,
        int availableQuantity,
        String imageUrl
    ) {}

    public record ChatMessage(
        String role,
        String content,
        String providerMode,
        List<SuggestedProduct> suggestedProducts,
        LocalDateTime timestamp
    ) {}

    public record ChatResponse(
        String sessionId,
        String reply,
        String providerMode,
        List<SuggestedProduct> suggestedProducts,
        LocalDateTime timestamp
    ) {}

    public record ConversationHistory(
        String sessionId,
        String storageMode,
        List<ChatMessage> messages
    ) {}
}
