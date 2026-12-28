package com.mss.shopsphere_backend.order.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mss.shopsphere_backend.order.entity.VendorOrder;

public interface VendorOrderRepository
        extends JpaRepository<VendorOrder, Long> {

    List<VendorOrder> findByOrder_Id(Long orderId);

    List<VendorOrder> findByVendor_IdOrderByCreatedAtDesc(Long vendorId);

    @Query("""
        SELECT DISTINCT vo
        FROM VendorOrder vo
        JOIN FETCH vo.vendor
        LEFT JOIN FETCH vo.items i
        LEFT JOIN FETCH i.product
        WHERE vo.order.id IN :orderIds
        ORDER BY vo.id ASC
        """)
    List<VendorOrder> findByOrderIdsWithDetails(
            @Param("orderIds") Collection<Long> orderIds
    );
}