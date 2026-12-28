
package com.mss.shopsphere_backend.order.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.mss.shopsphere_backend.inventory.entity.Inventory;
import com.mss.shopsphere_backend.inventory.repository.InventoryRepository;
import com.mss.shopsphere_backend.order.dto.CheckoutResponse;
import com.mss.shopsphere_backend.order.dto.OrderItemResponse;
import com.mss.shopsphere_backend.order.dto.VendorOrderResponse;
import com.mss.shopsphere_backend.order.entity.Order;
import com.mss.shopsphere_backend.order.entity.OrderItem;
import com.mss.shopsphere_backend.order.entity.OrderStatus;
import com.mss.shopsphere_backend.order.entity.PaymentStatus;
import com.mss.shopsphere_backend.order.entity.VendorOrder;
import com.mss.shopsphere_backend.order.entity.VendorOrderStatus;
import com.mss.shopsphere_backend.order.repository.OrderRepository;
import com.mss.shopsphere_backend.order.repository.VendorOrderRepository;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final VendorOrderRepository vendorOrderRepository;
    private final InventoryRepository inventoryRepository;

    public OrderService(
            OrderRepository orderRepository,
            VendorOrderRepository vendorOrderRepository,
            InventoryRepository inventoryRepository) {

        this.orderRepository = orderRepository;
        this.vendorOrderRepository = vendorOrderRepository;
        this.inventoryRepository = inventoryRepository;
    }

    // 1. Customer order history (batch-loaded to eliminate N+1 queries)
    @Transactional(readOnly = true)
    public Page<CheckoutResponse> getOrderHistory(
            Long userId, int page, int size) {

        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid pagination parameters. Size must be between 1 and 100."
            );
        }

        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(Sort.Direction.DESC, "createdAt")
        );

        Page<Order> orderPage = orderRepository.findByUser_Id(userId, pageable);
        List<Order> orders = orderPage.getContent();

        if (orders.isEmpty()) {
            return orderPage.map(o -> toResponse(o, List.of()));
        }

        List<Long> orderIds = orders.stream().map(Order::getId).toList();
        Map<Long, List<VendorOrder>> vendorOrdersByOrderId = new LinkedHashMap<>();

        for (VendorOrder vo : vendorOrderRepository.findByOrderIdsWithDetails(orderIds)) {
            vendorOrdersByOrderId
                    .computeIfAbsent(vo.getOrder().getId(), k -> new ArrayList<>())
                    .add(vo);
        }

        return orderPage.map(order ->
                toResponse(order, vendorOrdersByOrderId.getOrDefault(order.getId(), List.of()))
        );
    }

    // 2. Get one order belonging to a customer (batch-loaded to eliminate N+1 queries)
    @Transactional(readOnly = true)
    public CheckoutResponse getOrderDetails(Long userId, Long orderId) {

        Order order = orderRepository.findByIdAndUser_Id(orderId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Order not found"
                ));

        List<VendorOrder> vendorOrders =
                vendorOrderRepository.findByOrderIdsWithDetails(List.of(order.getId()));

        return toResponse(order, vendorOrders);
    }

    // 3. Cancel order and restore inventory
    @Transactional
    public CheckoutResponse cancelOrder(Long userId, Long orderId) {

        Order order = orderRepository
                .findByIdAndUser_IdForUpdate(orderId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Order not found"
                ));

        // Idempotent cancellation:
        // Never restore stock a second time.
        if (order.getOrderStatus() == OrderStatus.CANCELLED) {
            return toResponse(order);
        }

        // Only pending orders can be cancelled by customers.
        if (order.getOrderStatus() != OrderStatus.PENDING) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only pending orders can be cancelled"
            );
        }

        for (VendorOrder vendorOrder : order.getVendorOrders()) {

            if (vendorOrder.getVendorOrderStatus()
                    != VendorOrderStatus.PENDING) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Order cannot be cancelled because a vendor has started processing it"
                );
            }
        }

        // Aggregate quantities by product.
        // This also protects against duplicate product rows.
        Map<Long, Integer> productQuantities = new LinkedHashMap<>();

        for (VendorOrder vendorOrder : order.getVendorOrders()) {
            for (OrderItem item : vendorOrder.getItems()) {

                productQuantities.merge(
                        item.getProduct().getId(),
                        item.getQuantity(),
                        Integer::sum
                );
            }
        }

        // Always acquire inventory locks in product ID order.
        // This reduces the possibility of database deadlocks.
        List<Long> productIds = new ArrayList<>(
                productQuantities.keySet()
        );

        productIds.sort(Comparator.naturalOrder());

        for (Long productId : productIds) {

            Inventory inventory = inventoryRepository
                    .findByProductIdForUpdate(productId)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.CONFLICT,
                            "Inventory not found for product: " + productId
                    ));

            int restoredQuantity = productQuantities.get(productId);

            inventory.setAvailableQuantity(
                    Math.addExact(
                            inventory.getAvailableQuantity(),
                            restoredQuantity
                    )
            );
        }

        // Mark all vendor orders cancelled.
        for (VendorOrder vendorOrder : order.getVendorOrders()) {
            vendorOrder.setVendorOrderStatus(
                    VendorOrderStatus.CANCELLED
            );
        }

        order.setOrderStatus(OrderStatus.CANCELLED);

        // Inventory and order changes commit together.
        return toResponse(order);
    }

    // 4. Convert entity to response DTO
    private CheckoutResponse toResponse(Order order) {
        return toResponse(order, order.getVendorOrders());
    }

    private CheckoutResponse toResponse(Order order, List<VendorOrder> vendorOrders) {

        List<VendorOrderResponse> vendorResponses =
                vendorOrders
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
