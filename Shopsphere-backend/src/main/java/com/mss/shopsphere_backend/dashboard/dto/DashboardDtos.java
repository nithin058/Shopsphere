package com.mss.shopsphere_backend.dashboard.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.mss.shopsphere_backend.order.dto.OrderItemResponse;
import com.mss.shopsphere_backend.order.entity.OrderStatus;
import com.mss.shopsphere_backend.order.entity.PaymentStatus;
import com.mss.shopsphere_backend.order.entity.VendorOrderStatus;
import com.mss.shopsphere_backend.product.entity.ProductStatus;
import com.mss.shopsphere_backend.user.entity.UserRole;

import jakarta.validation.constraints.NotNull;

public final class DashboardDtos {

    private DashboardDtos() {}

    public record StatusCount(String status, long count) {}

    public record CategoryProductCount(Long categoryId, String categoryName, long productCount) {}

    public record MonthlyMetric(String month, long orderCount, BigDecimal revenue) {}

    public record TopProductMetric(
        Long productId,
        String productName,
        String sku,
        long totalQuantity,
        BigDecimal totalRevenue
    ) {}

    public record VendorPerformanceMetric(
        Long vendorId,
        String businessName,
        long productCount,
        long orderCount,
        BigDecimal totalSales
    ) {}

    public record AdminOrderSummary(
        Long orderId,
        String orderNumber,
        Long userId,
        String customerName,
        String customerEmail,
        BigDecimal subtotal,
        BigDecimal totalAmount,
        OrderStatus orderStatus,
        PaymentStatus paymentStatus,
        String shippingCity,
        int vendorOrderCount,
        LocalDateTime createdAt,
        List<VendorOrderDetailResponse> vendorOrders
    ) {}

    public record VendorOrderDetailResponse(
        Long vendorOrderId,
        Long orderId,
        String orderNumber,
        Long vendorId,
        String vendorName,
        String customerName,
        BigDecimal subtotal,
        VendorOrderStatus status,
        OrderStatus parentOrderStatus,
        LocalDateTime createdAt,
        List<OrderItemResponse> items
    ) {}

    public record AdminDashboardResponse(
        long totalProducts,
        long activeProducts,
        long totalCategories,
        long totalVendors,
        long activeVendors,
        long totalCustomers,
        long totalOrders,
        long pendingOrders,
        long lowStockProducts,
        long outOfStockProducts,
        BigDecimal totalRevenue,
        List<StatusCount> ordersByStatus,
        List<CategoryProductCount> productsByCategory,
        List<MonthlyMetric> monthlyOrders,
        List<TopProductMetric> topSellingProducts,
        List<VendorPerformanceMetric> vendorPerformance,
        List<AdminOrderSummary> recentOrders
    ) {}

    public record VendorDashboardResponse(
        Long vendorId,
        String businessName,
        long totalProducts,
        long activeProducts,
        long lowStockProducts,
        long outOfStockProducts,
        long totalOrders,
        long pendingOrders,
        BigDecimal totalSales,
        List<StatusCount> ordersByStatus,
        List<MonthlyMetric> monthlySales,
        List<TopProductMetric> topSellingProducts,
        List<VendorOrderDetailResponse> recentOrders
    ) {}

    public record CustomerSummaryResponse(
        Long id,
        String fullName,
        String email,
        UserRole role,
        Boolean active,
        long orderCount,
        BigDecimal totalSpent,
        LocalDateTime createdAt
    ) {}

    public record BestSellerProductResponse(
        Long id,
        Long vendorId,
        String vendorName,
        Long categoryId,
        String categoryName,
        String name,
        String sku,
        String description,
        BigDecimal price,
        ProductStatus status,
        long totalSold,
        String imageUrl
    ) {}

    public record OrderStatusUpdateRequest(@NotNull OrderStatus status) {}

    public record VendorOrderStatusUpdateRequest(@NotNull VendorOrderStatus status) {}
}
