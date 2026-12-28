package com.mss.shopsphere_backend.dashboard.controller;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import com.mss.shopsphere_backend.dashboard.dto.DashboardDtos.*;
import com.mss.shopsphere_backend.dashboard.service.DashboardService;
import com.mss.shopsphere_backend.order.entity.OrderStatus;
import com.mss.shopsphere_backend.order.entity.VendorOrderStatus;

import jakarta.validation.Valid;

/**
 * Aggregation, admin overview, vendor overview, customer listing,
 * and best-seller endpoints backed by live MySQL queries.
 * Demo-only (no Spring Security configured yet).
 */
@RestController
@RequestMapping("/api/v1")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/admin/dashboard")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<AdminDashboardResponse> getAdminDashboard() {
        return ResponseEntity.ok(dashboardService.getAdminDashboard());
    }

    @GetMapping("/admin/orders")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Page<AdminOrderSummary>> getAdminOrders(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) String search) {
        return ResponseEntity.ok(dashboardService.getAdminOrders(page, size, status, search));
    }

    @PatchMapping("/admin/orders/{orderId}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<AdminOrderSummary> updateOrderStatus(
            @PathVariable Long orderId,
            @Valid @RequestBody OrderStatusUpdateRequest request) {
        return ResponseEntity.ok(dashboardService.updateOrderStatus(orderId, request.status()));
    }

    @GetMapping("/users")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<CustomerSummaryResponse>> listCustomers(
            @RequestParam(required = false) String search) {
        return ResponseEntity.ok(dashboardService.listCustomers(search));
    }

    @GetMapping("/vendors/{vendorId}/dashboard")
    @PreAuthorize("hasAnyRole('VENDOR', 'ADMIN')")
    public ResponseEntity<VendorDashboardResponse> getVendorDashboard(
            @PathVariable Long vendorId) {
        return ResponseEntity.ok(dashboardService.getVendorDashboard(vendorId));
    }

    @GetMapping("/vendors/{vendorId}/orders")
    @PreAuthorize("hasAnyRole('VENDOR', 'ADMIN')")
    public ResponseEntity<List<VendorOrderDetailResponse>> getVendorOrders(
            @PathVariable Long vendorId,
            @RequestParam(required = false) VendorOrderStatus status) {
        return ResponseEntity.ok(dashboardService.getVendorOrders(vendorId, status));
    }

    @PatchMapping("/vendors/{vendorId}/orders/{vendorOrderId}/status")
    @PreAuthorize("hasAnyRole('VENDOR', 'ADMIN')")
    public ResponseEntity<VendorOrderDetailResponse> updateVendorOrderStatus(
            @PathVariable Long vendorId,
            @PathVariable Long vendorOrderId,
            @Valid @RequestBody VendorOrderStatusUpdateRequest request) {
        return ResponseEntity.ok(
            dashboardService.updateVendorOrderStatus(vendorId, vendorOrderId, request.status()));
    }

    @GetMapping("/products/best-sellers")
    public ResponseEntity<List<BestSellerProductResponse>> getBestSellers(
            @RequestParam(defaultValue = "8") int limit) {
        return ResponseEntity.ok(dashboardService.getBestSellers(limit));
    }
}
