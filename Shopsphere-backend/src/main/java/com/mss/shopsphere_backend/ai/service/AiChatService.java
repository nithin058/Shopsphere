package com.mss.shopsphere_backend.ai.service;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

import com.mss.shopsphere_backend.ai.dto.AiDtos.*;
import com.mss.shopsphere_backend.category.entity.Category;
import com.mss.shopsphere_backend.category.repository.CategoryRepository;
import com.mss.shopsphere_backend.inventory.entity.Inventory;
import com.mss.shopsphere_backend.inventory.repository.InventoryRepository;
import com.mss.shopsphere_backend.order.entity.Order;
import com.mss.shopsphere_backend.order.repository.OrderRepository;
import com.mss.shopsphere_backend.product.dto.ProductThumbnailResponse;
import com.mss.shopsphere_backend.product.entity.Product;
import com.mss.shopsphere_backend.product.entity.ProductStatus;
import com.mss.shopsphere_backend.product.repository.ProductImageRepository;
import com.mss.shopsphere_backend.product.repository.ProductRepository;

import org.springframework.data.domain.PageRequest;

/**
 * Grounded AI Shopping Assistant service.
 *
 * Uses live MySQL catalog, stock, category, and non-sensitive order summaries.
 * Never sends customer emails, phone numbers, or shipping addresses to external AI providers.
 * Calls Google Gemini REST API when GEMINI_API_KEY is configured; gracefully falls back
 * to a deterministic, live-catalog assistant when no key is set or the external API fails.
 */
@Service
public class AiChatService {

    private static final Logger log = LoggerFactory.getLogger(AiChatService.class);
    private static final Pattern BUDGET_PATTERN = Pattern.compile("(?:under|below|less than|max|budget|upto|up to)\\s*(?:rs\\.?|inr|₹)?\\s*([0-9,]+)", Pattern.CASE_INSENSITIVE);

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final InventoryRepository inventoryRepository;
    private final ProductImageRepository productImageRepository;
    private final OrderRepository orderRepository;
    private final ConversationStore conversationStore;
    private final String geminiApiKey;
    private final String geminiModel;

    public AiChatService(
            ProductRepository productRepository,
            CategoryRepository categoryRepository,
            InventoryRepository inventoryRepository,
            ProductImageRepository productImageRepository,
            OrderRepository orderRepository,
            ConversationStore conversationStore,
            @Value("${shopsphere.ai.gemini-api-key:}") String geminiApiKey,
            @Value("${shopsphere.ai.gemini-model:gemini-2.0-flash}") String geminiModel) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.inventoryRepository = inventoryRepository;
        this.productImageRepository = productImageRepository;
        this.orderRepository = orderRepository;
        this.conversationStore = conversationStore;
        this.geminiApiKey = geminiApiKey == null ? "" : geminiApiKey.trim();
        this.geminiModel = geminiModel;
    }

    @Transactional(readOnly = true)
    public ChatResponse chat(ChatRequest request) {
        String sessionId = (request.sessionId() == null || request.sessionId().isBlank())
            ? UUID.randomUUID().toString()
            : request.sessionId().trim();
        String userText = request.message().trim();
        String lower = userText.toLowerCase(Locale.ROOT);

        conversationStore.append(sessionId, new ChatMessage("user", userText, null, List.of(), LocalDateTime.now()));

        // Gather non-sensitive live catalog context from MySQL
        List<Product> activeProducts = productRepository.findAllByOrderByCreatedAtDesc()
            .stream().filter(p -> p.getStatus() == ProductStatus.ACTIVE).toList();
        Map<Long, Integer> stockMap = new LinkedHashMap<>();
        for (Inventory inv : inventoryRepository.findAll()) {
            stockMap.put(inv.getProduct().getId(), inv.getAvailableQuantity());
        }
        List<Category> categories = categoryRepository.findAllByOrderByNameAsc();

        BigDecimal maxBudget = extractBudget(lower);
        List<Product> matched = matchProducts(activeProducts, lower, maxBudget);
        List<SuggestedProduct> suggestions = toSuggestedProducts(matched.stream().limit(5).toList(), stockMap);

        String reply = null;
        String mode = "LOCAL_CATALOG_FALLBACK";

        if (!geminiApiKey.isEmpty()) {
            try {
                String context = buildSafeContext(activeProducts, stockMap, categories, request.userId(), lower);
                reply = callGemini(context, userText);
                mode = "GEMINI";
            } catch (Exception ex) {
                log.warn("Gemini AI call failed; falling back to local catalog assistant: {}", ex.getMessage());
            }
        }

        if (reply == null || reply.isBlank()) {
            reply = buildLocalReply(lower, categories, suggestions, stockMap, activeProducts, request.userId(), maxBudget);
        }

        LocalDateTime now = LocalDateTime.now();
        conversationStore.append(sessionId, new ChatMessage("assistant", reply, mode, suggestions, now));
        return new ChatResponse(sessionId, reply, mode, suggestions, now);
    }

    public ConversationHistory getHistory(String sessionId) {
        return new ConversationHistory(sessionId, conversationStore.storageMode(), conversationStore.getHistory(sessionId));
    }

    private BigDecimal extractBudget(String lower) {
        Matcher m = BUDGET_PATTERN.matcher(lower);
        if (m.find()) {
            try {
                return new BigDecimal(m.group(1).replace(",", ""));
            } catch (NumberFormatException ignored) {}
        }
        return null;
    }

    private List<Product> matchProducts(List<Product> all, String lower, BigDecimal maxBudget) {
        List<String> tokens = List.of(lower.replaceAll("[^a-z0-9 ]", " ").split("\\s+"))
            .stream()
            .filter(t -> t.length() >= 3)
            .filter(t -> !List.of("the", "and", "for", "with", "show", "find", "best", "under", "below",
                "less", "than", "price", "have", "you", "what", "are", "me", "recommend", "compare",
                "want", "need", "buy", "looking", "please", "can", "tell", "about", "products", "product",
                "inr", "rupees", "stock", "available", "order", "orders", "track", "status").contains(t))
            .toList();

        List<ScoredProduct> scored = new ArrayList<>();
        for (Product p : all) {
            if (maxBudget != null && p.getPrice().compareTo(maxBudget) > 0) {
                continue;
            }
            String hay = (p.getName() + " " + p.getCategory().getName() + " "
                + p.getVendor().getBusinessName() + " " + (p.getDescription() == null ? "" : p.getDescription()))
                .toLowerCase(Locale.ROOT);
            int score = 0;
            for (String t : tokens) {
                if (hay.contains(t)) score += p.getName().toLowerCase(Locale.ROOT).contains(t) ? 3 : 1;
            }
            if (score > 0 || (tokens.isEmpty() && maxBudget != null)) {
                scored.add(new ScoredProduct(p, score));
            }
        }

        scored.sort(Comparator.comparingInt(ScoredProduct::score).reversed()
            .thenComparing(sp -> sp.product().getPrice()));
        return scored.stream().map(ScoredProduct::product).toList();
    }

    private List<SuggestedProduct> toSuggestedProducts(List<Product> products, Map<Long, Integer> stockMap) {
        if (products.isEmpty()) return List.of();
        List<Long> ids = products.stream().map(Product::getId).toList();
        Map<Long, String> thumbMap = new LinkedHashMap<>();
        for (ProductThumbnailResponse t : productImageRepository.findThumbnailsByProductIds(ids)) {
            thumbMap.put(t.productId(), t.imageUrl());
        }
        return products.stream().map(p -> new SuggestedProduct(
            p.getId(), p.getName(), p.getCategory().getName(), p.getVendor().getBusinessName(),
            p.getPrice(), stockMap.getOrDefault(p.getId(), 0), thumbMap.get(p.getId())
        )).toList();
    }

    private String buildLocalReply(
            String lower, List<Category> categories, List<SuggestedProduct> suggestions,
            Map<Long, Integer> stockMap, List<Product> activeProducts, Long userId, BigDecimal maxBudget) {

        if (lower.contains("order") || lower.contains("track")) {
            Long targetUser = userId == null ? 1L : userId;
            List<Order> orders = orderRepository.findByUser_Id(targetUser, PageRequest.of(0, 5)).getContent();
            if (orders.isEmpty()) {
                return "You don't have any orders yet. Visit the Shop page to explore products!";
            }
            StringBuilder sb = new StringBuilder("Here are your recent orders (demo customer #")
                .append(targetUser).append("):\n");
            for (Order o : orders) {
                sb.append("• ").append(o.getOrderNumber())
                  .append(" — ₹").append(o.getTotalAmount())
                  .append(" (").append(o.getOrderStatus()).append(")\n");
            }
            return sb.toString().trim();
        }

        if (lower.contains("categor")) {
            String names = categories.stream().filter(Category::isActive)
                .map(Category::getName).reduce((a, b) -> a + ", " + b).orElse("none");
            return "ShopSphere currently offers " + categories.size() + " categories: " + names
                + ". Ask me about any category or budget (e.g., \"headphones under 30000\" or \"compare laptops\").";
        }

        if (lower.contains("low stock") || lower.contains("out of stock")) {
            List<Product> out = activeProducts.stream()
                .filter(p -> stockMap.getOrDefault(p.getId(), 0) == 0).toList();
            List<Product> low = activeProducts.stream()
                .filter(p -> {
                    int q = stockMap.getOrDefault(p.getId(), 0);
                    return q > 0 && q <= 5;
                }).toList();
            return "Live stock summary:\n"
                + "• Out of stock (" + out.size() + "): " + out.stream().map(Product::getName).reduce((a, b) -> a + ", " + b).orElse("none") + "\n"
                + "• Low stock ≤ 5 (" + low.size() + "): " + low.stream().map(Product::getName).reduce((a, b) -> a + ", " + b).orElse("none");
        }

        if (lower.contains("compare") && suggestions.size() >= 2) {
            StringBuilder sb = new StringBuilder("Here is a quick side-by-side comparison:\n");
            for (SuggestedProduct s : suggestions.stream().limit(3).toList()) {
                sb.append("• ").append(s.name()).append(" — ₹").append(s.price())
                  .append(" | ").append(s.availableQuantity() > 0 ? s.availableQuantity() + " in stock" : "Out of stock")
                  .append(" | Seller: ").append(s.vendorName()).append("\n");
            }
            return sb.toString().trim();
        }

        if (!suggestions.isEmpty()) {
            StringBuilder sb = new StringBuilder(maxBudget != null
                ? "Here are matching products under ₹" + maxBudget + ":\n"
                : "Here are the best matching products from our live catalog:\n");
            for (SuggestedProduct s : suggestions) {
                sb.append("• ").append(s.name()).append(" — ₹").append(s.price())
                  .append(" (").append(s.categoryName()).append(", ")
                  .append(s.availableQuantity() > 0 ? s.availableQuantity() + " in stock" : "Out of stock")
                  .append(")\n");
            }
            sb.append("Click any product card below to view full details or add it to your cart.");
            return sb.toString();
        }

        return "I'm your ShopSphere Catalog Assistant! I couldn't find an exact match for that query. "
            + "Try asking about \"compare laptops\", \"products under 5000\", \"categories\", \"out of stock\", or \"my orders\".";
    }

    private String buildSafeContext(
            List<Product> products, Map<Long, Integer> stockMap,
            List<Category> categories, Long userId, String lower) {
        StringBuilder sb = new StringBuilder();
        sb.append("You are ShopSphere's helpful shopping assistant. Prices are in INR (₹). "
            + "Answer concisely using ONLY the catalog data below.\nCategories: ");
        sb.append(categories.stream().map(Category::getName).reduce((a, b) -> a + ", " + b).orElse(""));
        sb.append("\nProducts:\n");
        for (Product p : products.stream().limit(40).toList()) {
            sb.append("- ").append(p.getName())
              .append(" | ").append(p.getCategory().getName())
              .append(" | ₹").append(p.getPrice())
              .append(" | Stock: ").append(stockMap.getOrDefault(p.getId(), 0))
              .append(" | Seller: ").append(p.getVendor().getBusinessName()).append("\n");
        }
        if (lower.contains("order") || lower.contains("track")) {
            Long targetUser = userId == null ? 1L : userId;
            List<Order> orders = orderRepository.findByUser_Id(targetUser, PageRequest.of(0, 5)).getContent();
            sb.append("Customer recent order summaries (no PII):\n");
            for (Order o : orders) {
                sb.append("- ").append(o.getOrderNumber())
                  .append(" | ₹").append(o.getTotalAmount())
                  .append(" | ").append(o.getOrderStatus()).append("\n");
            }
        }
        return sb.toString();
    }

    @SuppressWarnings("unchecked")
    private String callGemini(String context, String userMessage) {
        String url = "https://generativelanguage.googleapis.com/v1beta/models/" + geminiModel
            + ":generateContent?key=" + geminiApiKey;

        Map<String, Object> body = Map.of(
            "contents", List.of(
                Map.of("role", "user", "parts", List.of(
                    Map.of("text", context + "\nCustomer question: " + userMessage)
                ))
            )
        );

        RestClient client = RestClient.builder().build();
        Map<String, Object> response = client.post()
            .uri(url)
            .contentType(MediaType.APPLICATION_JSON)
            .body(body)
            .retrieve()
            .body(Map.class);

        if (response == null) return null;
        List<Map<String, Object>> candidates = (List<Map<String, Object>>) response.get("candidates");
        if (candidates == null || candidates.isEmpty()) return null;
        Map<String, Object> content = (Map<String, Object>) candidates.get(0).get("content");
        if (content == null) return null;
        List<Map<String, Object>> parts = (List<Map<String, Object>>) content.get("parts");
        if (parts == null || parts.isEmpty()) return null;
        return (String) parts.get(0).get("text");
    }

    private record ScoredProduct(Product product, int score) {}
}
