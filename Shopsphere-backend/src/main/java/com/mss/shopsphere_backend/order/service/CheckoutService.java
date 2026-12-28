
package com.mss.shopsphere_backend.order.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Caching;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.mss.shopsphere_backend.cart.entity.Cart;
import com.mss.shopsphere_backend.cart.entity.CartItem;
import com.mss.shopsphere_backend.cart.repository.CartRepository;
import com.mss.shopsphere_backend.config.CacheAndSchedulingConfig;
import com.mss.shopsphere_backend.inventory.entity.Inventory;
import com.mss.shopsphere_backend.inventory.repository.InventoryRepository;
import com.mss.shopsphere_backend.order.dto.CheckoutRequest;
import com.mss.shopsphere_backend.order.dto.CheckoutResponse;
import com.mss.shopsphere_backend.order.dto.OrderItemResponse;
import com.mss.shopsphere_backend.order.dto.VendorOrderResponse;
import com.mss.shopsphere_backend.order.entity.Order;
import com.mss.shopsphere_backend.order.entity.OrderItem;
import com.mss.shopsphere_backend.order.entity.VendorOrder;
import com.mss.shopsphere_backend.order.repository.OrderRepository;
import com.mss.shopsphere_backend.outbox.service.OutboxService;
import com.mss.shopsphere_backend.product.entity.Product;
import com.mss.shopsphere_backend.product.entity.ProductStatus;
import com.mss.shopsphere_backend.user.entity.User;
import com.mss.shopsphere_backend.user.repository.UserRepository;
import com.mss.shopsphere_backend.vendor.entity.Vendor;
import com.mss.shopsphere_backend.vendor.entity.VendorStatus;

@Service
public class CheckoutService {

    private static final Logger log = LoggerFactory.getLogger(CheckoutService.class);

    private final CartRepository cartRepository;
    private final UserRepository userRepository;
    private final InventoryRepository inventoryRepository;
    private final OrderRepository orderRepository;
    private final OutboxService outboxService;

    public CheckoutService(
            CartRepository cartRepository,
            UserRepository userRepository,
            InventoryRepository inventoryRepository,
            OrderRepository orderRepository,
            OutboxService outboxService) {

        this.cartRepository = cartRepository;
        this.userRepository = userRepository;
        this.inventoryRepository = inventoryRepository;
        this.orderRepository = orderRepository;
        this.outboxService = outboxService;
    }

    @Transactional
    @Caching(evict = {
        @CacheEvict(value = CacheAndSchedulingConfig.CACHE_ADMIN_DASHBOARD, allEntries = true),
        @CacheEvict(value = CacheAndSchedulingConfig.CACHE_BEST_SELLERS, allEntries = true)
    })
    public CheckoutResponse checkout(
            Long userId,
            String idempotencyKey,
            CheckoutRequest request) {

        // 1. Validate idempotency key
        if (idempotencyKey == null
                || idempotencyKey.isBlank()
                || idempotencyKey.length() > 100) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A valid Idempotency-Key header is required"
            );
        }

        // 2. Validate customer
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found"
                ));

        if (!Boolean.TRUE.equals(user.getActive())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Inactive users cannot place orders"
            );
        }

        // 3. Check whether this checkout was already completed
        CheckoutResponse existingResponse =
                findExistingOrder(userId, idempotencyKey);

        if (existingResponse != null) {
            return existingResponse;
        }

        // 4. Lock customer's cart
        Cart cart = cartRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Cart not found"
                ));

        // Recheck after acquiring the cart lock.
        // Another checkout request may have completed while we waited.
        existingResponse = findExistingOrder(userId, idempotencyKey);

        if (existingResponse != null) {
            return existingResponse;
        }

        List<CartItem> cartItems = new ArrayList<>(cart.getItems());

        if (cartItems.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cannot checkout an empty cart"
            );
        }

        // 5. Process products in consistent ID order.
        // This reduces the risk of database deadlocks.
        cartItems.sort(
                Comparator.comparing(
                        item -> item.getProduct().getId()
                )
        );

        Map<Long, List<CartItem>> vendorGroups =
                new LinkedHashMap<>();

        BigDecimal subtotal = BigDecimal.ZERO;

        // 6. Validate products, vendors and reserve stock
        for (CartItem cartItem : cartItems) {

            Product product = cartItem.getProduct();

            if (cartItem.getQuantity() == null
                    || cartItem.getQuantity() <= 0) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Invalid cart item quantity"
                );
            }

            if (product.getStatus() != ProductStatus.ACTIVE) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Product is not available: " + product.getName()
                );
            }

            Vendor vendor = product.getVendor();

            if (vendor == null
                    || vendor.getStatus() != VendorStatus.ACTIVE) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Vendor is not active for product: "
                                + product.getName()
                );
            }

            // Acquire pessimistic write lock on inventory
            Inventory inventory =
                    inventoryRepository.findByProductIdForUpdate(
                            product.getId()
                    ).orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.CONFLICT,
                            "Inventory not found for product: "
                                    + product.getName()
                    ));

            int requestedQuantity = cartItem.getQuantity();
            int availableQuantity = inventory.getAvailableQuantity();

            if (availableQuantity < requestedQuantity) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Insufficient stock for product: "
                                + product.getName()
                );
            }

            // Reserve stock by reducing available quantity.
            inventory.setAvailableQuantity(
                    availableQuantity - requestedQuantity
            );

            // Calculate using the current database price.
            BigDecimal lineTotal = product.getPrice()
                    .multiply(BigDecimal.valueOf(requestedQuantity));

            subtotal = subtotal.add(lineTotal);

            // Group using actual vendor ID from the database.
            vendorGroups.computeIfAbsent(
                    vendor.getId(),
                    key -> new ArrayList<>()
            ).add(cartItem);
        }

        // 7. Create parent order
        Order order = new Order();

        order.setUser(user);
        order.setOrderNumber(
                "SS-" + UUID.randomUUID().toString()
                        .replace("-", "").toUpperCase()
        );
        order.setIdempotencyKey(idempotencyKey);

        order.setSubtotal(subtotal);
        order.setShippingFee(BigDecimal.ZERO);
        order.setTaxAmount(BigDecimal.ZERO);
        order.setDiscountAmount(BigDecimal.ZERO);

        // Initial pricing policy: no shipping, tax or discounts.
        order.setTotalAmount(subtotal);

        order.setShippingName(request.shippingName());
        order.setShippingPhone(request.shippingPhone());
        order.setShippingAddress(request.shippingAddress());
        order.setShippingCity(request.shippingCity());
        order.setShippingPostalCode(request.shippingPostalCode());

        // 8. Create one vendor order for each vendor
        for (List<CartItem> vendorCartItems : vendorGroups.values()) {

            Product firstProduct =
                    vendorCartItems.get(0).getProduct();

            Vendor vendor = firstProduct.getVendor();

            VendorOrder vendorOrder = new VendorOrder();

            vendorOrder.setVendor(vendor);

            BigDecimal vendorSubtotal = BigDecimal.ZERO;

            // 9. Create order-item snapshots
            for (CartItem cartItem : vendorCartItems) {

                Product product = cartItem.getProduct();

                BigDecimal unitPrice = product.getPrice();

                BigDecimal lineTotal = unitPrice.multiply(
                        BigDecimal.valueOf(cartItem.getQuantity())
                );

                OrderItem orderItem = new OrderItem();

                orderItem.setProduct(product);
                orderItem.setProductName(product.getName());
                orderItem.setSku(product.getSku());
                orderItem.setUnitPrice(unitPrice);
                orderItem.setQuantity(cartItem.getQuantity());
                orderItem.setLineTotal(lineTotal);

                vendorOrder.addItem(orderItem);

                vendorSubtotal = vendorSubtotal.add(lineTotal);
            }

            vendorOrder.setSubtotal(vendorSubtotal);

            order.addVendorOrder(vendorOrder);
        }

        // 10. Clear cart only after all order data is prepared
        cart.getItems().clear();

        // 11. Save parent and child orders.
        // CascadeType.ALL persists vendor orders and order items.
        Order savedOrder = orderRepository.saveAndFlush(order);

        // 12. Transactional Outbox: enqueue ORDER_CREATED inside the SAME MySQL transaction.
        String eventPayload = """
            {"orderId":%d,"orderNumber":"%s","userId":%d,"totalAmount":%s,"vendorOrderCount":%d}
            """.formatted(
                savedOrder.getId(),
                savedOrder.getOrderNumber(),
                user.getId(),
                savedOrder.getTotalAmount().toPlainString(),
                savedOrder.getVendorOrders().size()
            ).trim();
        outboxService.enqueue("ORDER", String.valueOf(savedOrder.getId()), "ORDER_CREATED", eventPayload);
        log.info("Order placed: orderId={}, orderNumber={}, userId={}, totalAmount={}, vendorOrders={}",
            savedOrder.getId(), savedOrder.getOrderNumber(), user.getId(),
            savedOrder.getTotalAmount(), savedOrder.getVendorOrders().size());

        // Inventory, cart, order, and outbox event commit atomically.
        return toResponse(savedOrder);
    }

    private CheckoutResponse findExistingOrder(
            Long userId,
            String idempotencyKey) {

        return orderRepository.findByIdempotencyKey(idempotencyKey)
                .map(existingOrder -> {

                    if (!existingOrder.getUser().getId().equals(userId)) {
                        throw new ResponseStatusException(
                                HttpStatus.CONFLICT,
                                "Idempotency key belongs to another user"
                        );
                    }

                    return toResponse(existingOrder);
                })
                .orElse(null);
    }

    private CheckoutResponse toResponse(Order order) {

        List<VendorOrderResponse> vendorResponses =
                order.getVendorOrders()
                        .stream()
                        .map(vendorOrder -> {

                            List<OrderItemResponse> itemResponses =
                                    vendorOrder.getItems()
                                            .stream()
                                            .map(item ->
                                                    new OrderItemResponse(
                                                            item.getId(),
                                                            item.getProduct().getId(),
                                                            item.getProductName(),
                                                            item.getSku(),
                                                            item.getUnitPrice(),
                                                            item.getQuantity(),
                                                            item.getLineTotal()
                                                    )
                                            )
                                            .toList();

                            return new VendorOrderResponse(
                                    vendorOrder.getId(),
                                    vendorOrder.getVendor().getId(),
                                    vendorOrder.getVendor().getBusinessName(),
                                    vendorOrder.getSubtotal(),
                                    vendorOrder.getVendorOrderStatus(),
                                    itemResponses
                            );
                        })
                        .toList();

        return new CheckoutResponse(
                order.getId(),
                order.getOrderNumber(),
                order.getSubtotal(),
                order.getShippingFee(),
                order.getTaxAmount(),
                order.getDiscountAmount(),
                order.getTotalAmount(),
                order.getOrderStatus(),
                order.getPaymentStatus(),
                order.getCreatedAt(),
                vendorResponses
        );
    }
}
