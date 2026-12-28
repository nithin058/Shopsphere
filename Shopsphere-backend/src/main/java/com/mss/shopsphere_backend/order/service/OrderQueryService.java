package com.mss.shopsphere_backend.order.service;

import java.util.ArrayList;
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

import com.mss.shopsphere_backend.order.dto.CheckoutResponse;
import com.mss.shopsphere_backend.order.dto.OrderItemResponse;
import com.mss.shopsphere_backend.order.dto.VendorOrderResponse;
import com.mss.shopsphere_backend.order.entity.Order;
import com.mss.shopsphere_backend.order.entity.OrderItem;
import com.mss.shopsphere_backend.order.entity.VendorOrder;
import com.mss.shopsphere_backend.order.repository.OrderRepository;
import com.mss.shopsphere_backend.order.repository.VendorOrderRepository;
import com.mss.shopsphere_backend.user.repository.UserRepository;

@Service
public class OrderQueryService {

    private final OrderRepository orderRepository;
    private final VendorOrderRepository vendorOrderRepository;
    private final UserRepository userRepository;

    public OrderQueryService(
            OrderRepository orderRepository,
            VendorOrderRepository vendorOrderRepository,
            UserRepository userRepository) {

        this.orderRepository = orderRepository;
        this.vendorOrderRepository = vendorOrderRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public Page<CheckoutResponse> getOrderHistory(
            Long userId,
            int page,
            int size) {

        if (page < 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page number cannot be negative");
        }

        if (size < 1 || size > 50) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page size must be between 1 and 50");
        }

        if (!userRepository.existsById(userId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "User not found");
        }

        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(
                        Sort.Order.desc("createdAt"),
                        Sort.Order.desc("id")));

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
                toResponse(order, vendorOrdersByOrderId.getOrDefault(order.getId(), List.of())));
    }

    @Transactional(readOnly = true)
    public CheckoutResponse getOrderDetails(
            Long userId,
            Long orderId) {

        Order order = orderRepository
                .findByIdAndUser_Id(orderId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Order not found"));

        List<VendorOrder> vendorOrders =
                vendorOrderRepository.findByOrderIdsWithDetails(List.of(order.getId()));

        return toResponse(order, vendorOrders);
    }

    private CheckoutResponse toResponse(Order order, List<VendorOrder> vendorOrders) {

        List<VendorOrderResponse> vendorResponses =
                vendorOrders
                        .stream()
                        .map(this::toVendorOrderResponse)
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

    private VendorOrderResponse toVendorOrderResponse(
            VendorOrder vendorOrder) {

        List<OrderItemResponse> itemResponses =
                vendorOrder.getItems()
                        .stream()
                        .map(this::toOrderItemResponse)
                        .toList();

        return new VendorOrderResponse(
                vendorOrder.getId(),
                vendorOrder.getVendor().getId(),
                vendorOrder.getVendor().getBusinessName(),
                vendorOrder.getSubtotal(),
                vendorOrder.getVendorOrderStatus(),
                itemResponses
        );
    }

    private OrderItemResponse toOrderItemResponse(OrderItem item) {

        return new OrderItemResponse(
                item.getId(),
                item.getProduct().getId(),
                item.getProductName(),
                item.getSku(),
                item.getUnitPrice(),
                item.getQuantity(),
                item.getLineTotal()
        );
    }
}