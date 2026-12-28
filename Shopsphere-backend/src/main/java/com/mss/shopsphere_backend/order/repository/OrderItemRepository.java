package com.mss.shopsphere_backend.order.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mss.shopsphere_backend.order.entity.OrderItem;

public interface OrderItemRepository
        extends JpaRepository<OrderItem, Long> {

    List<OrderItem> findByVendorOrder_Id(Long vendorOrderId);
}