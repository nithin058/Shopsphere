package com.mss.shopsphere_backend.dashboard.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.mss.shopsphere_backend.auth.security.AuthenticatedUserProvider;
import com.mss.shopsphere_backend.config.CacheAndSchedulingConfig;
import com.mss.shopsphere_backend.dashboard.dto.DashboardDtos.*;
import com.mss.shopsphere_backend.outbox.service.OutboxService;
import com.mss.shopsphere_backend.order.dto.OrderItemResponse;
import com.mss.shopsphere_backend.order.entity.Order;
import com.mss.shopsphere_backend.order.entity.OrderItem;
import com.mss.shopsphere_backend.order.entity.OrderStatus;
import com.mss.shopsphere_backend.order.entity.VendorOrder;
import com.mss.shopsphere_backend.order.entity.VendorOrderStatus;
import com.mss.shopsphere_backend.order.repository.OrderRepository;
import com.mss.shopsphere_backend.order.repository.VendorOrderRepository;
import com.mss.shopsphere_backend.product.dto.ProductThumbnailResponse;
import com.mss.shopsphere_backend.product.entity.Product;
import com.mss.shopsphere_backend.product.entity.ProductStatus;
import com.mss.shopsphere_backend.product.repository.ProductImageRepository;
import com.mss.shopsphere_backend.user.entity.UserRole;
import com.mss.shopsphere_backend.vendor.entity.Vendor;
import com.mss.shopsphere_backend.vendor.repository.VendorRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

@Service
public class DashboardService {

    @PersistenceContext
    private EntityManager em;

    private final OrderRepository orderRepository;
    private final VendorOrderRepository vendorOrderRepository;
    private final VendorRepository vendorRepository;
    private final ProductImageRepository productImageRepository;
    private final OutboxService outboxService;
    private final AuthenticatedUserProvider authUser;

    public DashboardService(
            OrderRepository orderRepository,
            VendorOrderRepository vendorOrderRepository,
            VendorRepository vendorRepository,
            ProductImageRepository productImageRepository,
            OutboxService outboxService,
            AuthenticatedUserProvider authUser) {
        this.orderRepository = orderRepository;
        this.vendorOrderRepository = vendorOrderRepository;
        this.vendorRepository = vendorRepository;
        this.productImageRepository = productImageRepository;
        this.outboxService = outboxService;
        this.authUser = authUser;
    }

    @Transactional(readOnly = true)
    @Cacheable(value = CacheAndSchedulingConfig.CACHE_ADMIN_DASHBOARD, key = "'overview'")
    public AdminDashboardResponse getAdminDashboard() {
        long totalProducts = singleLong("SELECT COUNT(p) FROM Product p");
        long activeProducts = singleLong(
            "SELECT COUNT(p) FROM Product p WHERE p.status = :s",
            Map.of("s", ProductStatus.ACTIVE));
        long totalCategories = singleLong("SELECT COUNT(c) FROM Category c");
        long totalVendors = singleLong("SELECT COUNT(v) FROM Vendor v");
        long activeVendors = singleLong(
            "SELECT COUNT(v) FROM Vendor v WHERE v.status = com.mss.shopsphere_backend.vendor.entity.VendorStatus.ACTIVE");
        long totalCustomers = singleLong(
            "SELECT COUNT(u) FROM User u WHERE u.role = :r",
            Map.of("r", UserRole.CUSTOMER));
        long totalOrders = singleLong("SELECT COUNT(o) FROM Order o");
        long pendingOrders = singleLong(
            "SELECT COUNT(o) FROM Order o WHERE o.orderStatus = :s",
            Map.of("s", OrderStatus.PENDING));
        long lowStockProducts = singleLong(
            "SELECT COUNT(i) FROM Inventory i WHERE i.availableQuantity > 0 AND i.availableQuantity <= i.lowStockThreshold");
        long outOfStockProducts = singleLong(
            "SELECT COUNT(i) FROM Inventory i WHERE i.availableQuantity = 0");
        BigDecimal totalRevenue = singleDecimal(
            "SELECT COALESCE(SUM(o.totalAmount), 0) FROM Order o WHERE o.orderStatus <> :c",
            Map.of("c", OrderStatus.CANCELLED));

        List<Object[]> statusRows = em.createQuery(
            "SELECT o.orderStatus, COUNT(o) FROM Order o GROUP BY o.orderStatus ORDER BY o.orderStatus",
            Object[].class).getResultList();
        List<StatusCount> ordersByStatus = statusRows.stream()
            .map(r -> new StatusCount(r[0].toString(), ((Number) r[1]).longValue()))
            .toList();

        List<Object[]> catRows = em.createQuery(
            "SELECT c.id, c.name, COUNT(p) FROM Category c LEFT JOIN Product p ON p.category.id = c.id "
                + "GROUP BY c.id, c.name ORDER BY COUNT(p) DESC, c.name ASC",
            Object[].class).getResultList();
        List<CategoryProductCount> productsByCategory = catRows.stream()
            .map(r -> new CategoryProductCount(
                ((Number) r[0]).longValue(),
                (String) r[1],
                ((Number) r[2]).longValue()))
            .toList();

        List<Object[]> monthRows = em.createNativeQuery(
            "SELECT DATE_FORMAT(created_at, '%Y-%m') AS ym, COUNT(*), "
                + "COALESCE(SUM(CASE WHEN order_status <> 'CANCELLED' THEN total_amount ELSE 0 END), 0) "
                + "FROM orders GROUP BY ym ORDER BY ym ASC")
            .getResultList();
        List<MonthlyMetric> monthlyOrders = monthRows.stream()
            .map(r -> new MonthlyMetric(
                (String) r[0],
                ((Number) r[1]).longValue(),
                toBigDecimal(r[2])))
            .toList();

        List<Object[]> topRows = em.createQuery(
            "SELECT p.id, p.name, p.sku, COALESCE(SUM(i.quantity), 0), COALESCE(SUM(i.lineTotal), 0) "
                + "FROM OrderItem i JOIN i.product p JOIN i.vendorOrder vo JOIN vo.order o "
                + "WHERE o.orderStatus <> :c "
                + "GROUP BY p.id, p.name, p.sku "
                + "ORDER BY SUM(i.quantity) DESC, SUM(i.lineTotal) DESC",
            Object[].class)
            .setParameter("c", OrderStatus.CANCELLED)
            .setMaxResults(8)
            .getResultList();
        List<TopProductMetric> topSellingProducts = topRows.stream()
            .map(r -> new TopProductMetric(
                ((Number) r[0]).longValue(),
                (String) r[1],
                (String) r[2],
                ((Number) r[3]).longValue(),
                toBigDecimal(r[4])))
            .toList();

        List<Object[]> vendorPerfRows = em.createNativeQuery(
            "SELECT v.id, v.business_name, "
                + "(SELECT COUNT(*) FROM products p WHERE p.vendor_id = v.id) AS prod_cnt, "
                + "(SELECT COUNT(*) FROM vendor_orders vo WHERE vo.vendor_id = v.id) AS ord_cnt, "
                + "COALESCE((SELECT SUM(vo.subtotal) FROM vendor_orders vo WHERE vo.vendor_id = v.id AND vo.vendor_order_status <> 'CANCELLED'), 0) AS sales "
                + "FROM vendors v ORDER BY sales DESC, prod_cnt DESC")
            .getResultList();
        List<VendorPerformanceMetric> vendorPerformance = vendorPerfRows.stream()
            .map(r -> new VendorPerformanceMetric(
                ((Number) r[0]).longValue(),
                (String) r[1],
                ((Number) r[2]).longValue(),
                ((Number) r[3]).longValue(),
                toBigDecimal(r[4])))
            .toList();

        List<AdminOrderSummary> recentOrders = getAdminOrders(0, 6, null, null).getContent();

        return new AdminDashboardResponse(
            totalProducts, activeProducts, totalCategories, totalVendors, activeVendors,
            totalCustomers, totalOrders, pendingOrders, lowStockProducts, outOfStockProducts,
            totalRevenue, ordersByStatus, productsByCategory, monthlyOrders,
            topSellingProducts, vendorPerformance, recentOrders
        );
    }

    @Transactional(readOnly = true)
    public Page<AdminOrderSummary> getAdminOrders(int page, int size, OrderStatus status, String search) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid pagination parameters");
        }

        StringBuilder where = new StringBuilder(" WHERE 1=1 ");
        Map<String, Object> params = new LinkedHashMap<>();

        if (status != null) {
            where.append(" AND o.orderStatus = :status ");
            params.put("status", status);
        }
        if (search != null && !search.isBlank()) {
            where.append(" AND (LOWER(o.orderNumber) LIKE :q OR LOWER(u.fullName) LIKE :q OR LOWER(u.email) LIKE :q OR LOWER(o.shippingCity) LIKE :q) ");
            params.put("q", "%" + search.trim().toLowerCase(Locale.ROOT) + "%");
        }

        var countQuery = em.createQuery("SELECT COUNT(o) FROM Order o JOIN o.user u" + where, Long.class);
        params.forEach(countQuery::setParameter);
        long total = countQuery.getSingleResult();

        var dataQuery = em.createQuery(
            "SELECT o FROM Order o JOIN FETCH o.user u" + where + " ORDER BY o.createdAt DESC, o.id DESC",
            Order.class);
        params.forEach(dataQuery::setParameter);
        dataQuery.setFirstResult(page * size);
        dataQuery.setMaxResults(size);
        List<Order> orders = dataQuery.getResultList();

        if (orders.isEmpty()) {
            return new PageImpl<>(List.of(), PageRequest.of(page, size), total);
        }

        List<Long> orderIds = orders.stream().map(Order::getId).toList();
        Map<Long, List<VendorOrderDetailResponse>> voMap = new LinkedHashMap<>();
        for (VendorOrder vo : vendorOrderRepository.findByOrderIdsWithDetails(orderIds)) {
            voMap.computeIfAbsent(vo.getOrder().getId(), k -> new ArrayList<>())
                .add(toVendorOrderDetail(vo));
        }

        List<AdminOrderSummary> summaries = orders.stream().map(o -> {
            List<VendorOrderDetailResponse> vos = voMap.getOrDefault(o.getId(), List.of());
            return new AdminOrderSummary(
                o.getId(),
                o.getOrderNumber(),
                o.getUser().getId(),
                o.getUser().getFullName(),
                o.getUser().getEmail(),
                o.getSubtotal(),
                o.getTotalAmount(),
                o.getOrderStatus(),
                o.getPaymentStatus(),
                o.getShippingCity(),
                vos.size(),
                o.getCreatedAt(),
                vos
            );
        }).toList();

        return new PageImpl<>(summaries, PageRequest.of(page, size), total);
    }

    @Transactional
    @Caching(evict = {
        @CacheEvict(value = CacheAndSchedulingConfig.CACHE_ADMIN_DASHBOARD, allEntries = true),
        @CacheEvict(value = CacheAndSchedulingConfig.CACHE_BEST_SELLERS, allEntries = true)
    })
    public AdminOrderSummary updateOrderStatus(Long orderId, OrderStatus newStatus) {
        Order order = orderRepository.findById(orderId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));

        OrderStatus previous = order.getOrderStatus();
        order.setOrderStatus(newStatus);
        orderRepository.save(order);

        String payload = """
            {"orderId":%d,"orderNumber":"%s","previousStatus":"%s","newStatus":"%s"}
            """.formatted(order.getId(), order.getOrderNumber(), previous.name(), newStatus.name()).trim();
        outboxService.enqueue("ORDER", String.valueOf(order.getId()), "ORDER_STATUS_UPDATED", payload);

        List<VendorOrderDetailResponse> vos = vendorOrderRepository
            .findByOrderIdsWithDetails(List.of(orderId))
            .stream()
            .map(this::toVendorOrderDetail)
            .toList();

        return new AdminOrderSummary(
            order.getId(),
            order.getOrderNumber(),
            order.getUser().getId(),
            order.getUser().getFullName(),
            order.getUser().getEmail(),
            order.getSubtotal(),
            order.getTotalAmount(),
            order.getOrderStatus(),
            order.getPaymentStatus(),
            order.getShippingCity(),
            vos.size(),
            order.getCreatedAt(),
            vos
        );
    }

    @Transactional(readOnly = true)
    public List<CustomerSummaryResponse> listCustomers(String search) {
        String q = (search == null || search.isBlank()) ? null : "%" + search.trim().toLowerCase(Locale.ROOT) + "%";

        List<Object[]> rows = em.createQuery(
            "SELECT u.id, u.fullName, u.email, u.role, u.active, u.createdAt, "
                + "COUNT(DISTINCT o.id), "
                + "COALESCE(SUM(CASE WHEN o.orderStatus <> :c THEN o.totalAmount ELSE 0 END), 0) "
                + "FROM User u LEFT JOIN Order o ON o.user.id = u.id "
                + "WHERE (:q IS NULL OR LOWER(u.fullName) LIKE :q OR LOWER(u.email) LIKE :q) "
                + "GROUP BY u.id, u.fullName, u.email, u.role, u.active, u.createdAt "
                + "ORDER BY u.id ASC",
            Object[].class)
            .setParameter("c", OrderStatus.CANCELLED)
            .setParameter("q", q)
            .getResultList();

        return rows.stream().map(r -> new CustomerSummaryResponse(
            ((Number) r[0]).longValue(),
            (String) r[1],
            (String) r[2],
            (UserRole) r[3],
            (Boolean) r[4],
            ((Number) r[6]).longValue(),
            toBigDecimal(r[7]),
            (LocalDateTime) r[5]
        )).toList();
    }

    @Transactional(readOnly = true)
    public VendorDashboardResponse getVendorDashboard(Long vendorId) {
        authUser.assertOwnsVendorOrAdmin(vendorId);

        Vendor vendor = vendorRepository.findById(vendorId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Vendor not found"));

        long totalProducts = singleLong(
            "SELECT COUNT(p) FROM Product p WHERE p.vendor.id = :vid",
            Map.of("vid", vendorId));
        long activeProducts = singleLong(
            "SELECT COUNT(p) FROM Product p WHERE p.vendor.id = :vid AND p.status = :s",
            Map.of("vid", vendorId, "s", ProductStatus.ACTIVE));
        long lowStockProducts = singleLong(
            "SELECT COUNT(i) FROM Inventory i WHERE i.product.vendor.id = :vid AND i.availableQuantity > 0 AND i.availableQuantity <= i.lowStockThreshold",
            Map.of("vid", vendorId));
        long outOfStockProducts = singleLong(
            "SELECT COUNT(i) FROM Inventory i WHERE i.product.vendor.id = :vid AND i.availableQuantity = 0",
            Map.of("vid", vendorId));
        long totalOrders = singleLong(
            "SELECT COUNT(vo) FROM VendorOrder vo WHERE vo.vendor.id = :vid",
            Map.of("vid", vendorId));
        long pendingOrders = singleLong(
            "SELECT COUNT(vo) FROM VendorOrder vo WHERE vo.vendor.id = :vid AND vo.vendorOrderStatus = :s",
            Map.of("vid", vendorId, "s", VendorOrderStatus.PENDING));
        BigDecimal totalSales = singleDecimal(
            "SELECT COALESCE(SUM(vo.subtotal), 0) FROM VendorOrder vo WHERE vo.vendor.id = :vid AND vo.vendorOrderStatus <> :c",
            Map.of("vid", vendorId, "c", VendorOrderStatus.CANCELLED));

        List<Object[]> statusRows = em.createQuery(
            "SELECT vo.vendorOrderStatus, COUNT(vo) FROM VendorOrder vo WHERE vo.vendor.id = :vid GROUP BY vo.vendorOrderStatus ORDER BY vo.vendorOrderStatus",
            Object[].class)
            .setParameter("vid", vendorId)
            .getResultList();
        List<StatusCount> ordersByStatus = statusRows.stream()
            .map(r -> new StatusCount(r[0].toString(), ((Number) r[1]).longValue()))
            .toList();

        List<Object[]> monthRows = em.createNativeQuery(
            "SELECT DATE_FORMAT(created_at, '%Y-%m') AS ym, COUNT(*), "
                + "COALESCE(SUM(CASE WHEN vendor_order_status <> 'CANCELLED' THEN subtotal ELSE 0 END), 0) "
                + "FROM vendor_orders WHERE vendor_id = :vid GROUP BY ym ORDER BY ym ASC")
            .setParameter("vid", vendorId)
            .getResultList();
        List<MonthlyMetric> monthlySales = monthRows.stream()
            .map(r -> new MonthlyMetric(
                (String) r[0],
                ((Number) r[1]).longValue(),
                toBigDecimal(r[2])))
            .toList();

        List<Object[]> topRows = em.createQuery(
            "SELECT p.id, p.name, p.sku, COALESCE(SUM(i.quantity), 0), COALESCE(SUM(i.lineTotal), 0) "
                + "FROM OrderItem i JOIN i.product p JOIN i.vendorOrder vo "
                + "WHERE vo.vendor.id = :vid AND vo.vendorOrderStatus <> :c "
                + "GROUP BY p.id, p.name, p.sku "
                + "ORDER BY SUM(i.quantity) DESC, SUM(i.lineTotal) DESC",
            Object[].class)
            .setParameter("vid", vendorId)
            .setParameter("c", VendorOrderStatus.CANCELLED)
            .setMaxResults(6)
            .getResultList();
        List<TopProductMetric> topSellingProducts = topRows.stream()
            .map(r -> new TopProductMetric(
                ((Number) r[0]).longValue(),
                (String) r[1],
                (String) r[2],
                ((Number) r[3]).longValue(),
                toBigDecimal(r[4])))
            .toList();

        List<VendorOrderDetailResponse> recentOrders = getVendorOrders(vendorId, null)
            .stream().limit(6).toList();

        return new VendorDashboardResponse(
            vendor.getId(),
            vendor.getBusinessName(),
            totalProducts, activeProducts, lowStockProducts, outOfStockProducts,
            totalOrders, pendingOrders, totalSales,
            ordersByStatus, monthlySales, topSellingProducts, recentOrders
        );
    }

    @Transactional(readOnly = true)
    public List<VendorOrderDetailResponse> getVendorOrders(Long vendorId, VendorOrderStatus status) {
        authUser.assertOwnsVendorOrAdmin(vendorId);

        if (!vendorRepository.existsById(vendorId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Vendor not found");
        }

        List<VendorOrder> vos = em.createQuery(
            "SELECT DISTINCT vo FROM VendorOrder vo "
                + "JOIN FETCH vo.order o "
                + "JOIN FETCH o.user "
                + "JOIN FETCH vo.vendor "
                + "LEFT JOIN FETCH vo.items i "
                + "LEFT JOIN FETCH i.product "
                + "WHERE vo.vendor.id = :vid "
                + "AND (:status IS NULL OR vo.vendorOrderStatus = :status) "
                + "ORDER BY vo.createdAt DESC, vo.id DESC",
            VendorOrder.class)
            .setParameter("vid", vendorId)
            .setParameter("status", status)
            .getResultList();

        return vos.stream().map(this::toVendorOrderDetail).toList();
    }

    @Transactional
    @CacheEvict(value = CacheAndSchedulingConfig.CACHE_ADMIN_DASHBOARD, allEntries = true)
    public VendorOrderDetailResponse updateVendorOrderStatus(
            Long vendorId, Long vendorOrderId, VendorOrderStatus newStatus) {
        authUser.assertOwnsVendorOrAdmin(vendorId);

        VendorOrder vo = vendorOrderRepository.findById(vendorOrderId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Vendor order not found"));

        if (!vo.getVendor().getId().equals(vendorId)) {
            throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Vendor order does not belong to the selected vendor");
        }

        VendorOrderStatus previous = vo.getVendorOrderStatus();
        vo.setVendorOrderStatus(newStatus);
        vendorOrderRepository.save(vo);

        String payload = """
            {"vendorOrderId":%d,"vendorId":%d,"previousStatus":"%s","newStatus":"%s"}
            """.formatted(vendorOrderId, vendorId, previous.name(), newStatus.name()).trim();
        outboxService.enqueue("VENDOR_ORDER", String.valueOf(vendorOrderId), "VENDOR_ORDER_STATUS_UPDATED", payload);

        List<VendorOrderDetailResponse> loaded = getVendorOrders(vendorId, null);
        return loaded.stream()
            .filter(item -> item.vendorOrderId().equals(vendorOrderId))
            .findFirst()
            .orElseGet(() -> toVendorOrderDetail(vo));
    }

    @Transactional(readOnly = true)
    @Cacheable(value = CacheAndSchedulingConfig.CACHE_BEST_SELLERS, key = "#limit")
    public List<BestSellerProductResponse> getBestSellers(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 24));

        List<Object[]> rows = em.createQuery(
            "SELECT p.id, v.id, v.businessName, c.id, c.name, p.name, p.sku, p.description, p.price, p.status, "
                + "COALESCE(SUM(i.quantity), 0) "
                + "FROM OrderItem i "
                + "JOIN i.product p "
                + "JOIN p.vendor v "
                + "JOIN p.category c "
                + "JOIN i.vendorOrder vo JOIN vo.order o "
                + "WHERE o.orderStatus <> :cancelled AND p.status = :active "
                + "GROUP BY p.id, v.id, v.businessName, c.id, c.name, p.name, p.sku, p.description, p.price, p.status "
                + "ORDER BY SUM(i.quantity) DESC, SUM(i.lineTotal) DESC",
            Object[].class)
            .setParameter("cancelled", OrderStatus.CANCELLED)
            .setParameter("active", ProductStatus.ACTIVE)
            .setMaxResults(safeLimit)
            .getResultList();

        if (rows.isEmpty()) {
            return List.of();
        }

        List<Long> productIds = rows.stream()
            .map(r -> ((Number) r[0]).longValue())
            .toList();

        Map<Long, String> thumbMap = new LinkedHashMap<>();
        for (ProductThumbnailResponse tr : productImageRepository.findThumbnailsByProductIds(productIds)) {
            thumbMap.put(tr.productId(), tr.imageUrl());
        }

        return rows.stream().map(r -> {
            Long id = ((Number) r[0]).longValue();
            return new BestSellerProductResponse(
                id,
                ((Number) r[1]).longValue(),
                (String) r[2],
                ((Number) r[3]).longValue(),
                (String) r[4],
                (String) r[5],
                (String) r[6],
                (String) r[7],
                toBigDecimal(r[8]),
                (ProductStatus) r[9],
                ((Number) r[10]).longValue(),
                thumbMap.get(id)
            );
        }).toList();
    }

    private VendorOrderDetailResponse toVendorOrderDetail(VendorOrder vo) {
        List<OrderItemResponse> items = vo.getItems().stream()
            .map(this::toOrderItemResponse)
            .toList();

        return new VendorOrderDetailResponse(
            vo.getId(),
            vo.getOrder().getId(),
            vo.getOrder().getOrderNumber(),
            vo.getVendor().getId(),
            vo.getVendor().getBusinessName(),
            vo.getOrder().getUser().getFullName(),
            vo.getSubtotal(),
            vo.getVendorOrderStatus(),
            vo.getOrder().getOrderStatus(),
            vo.getOrder().getCreatedAt(),
            items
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

    private long singleLong(String jpql) {
        return em.createQuery(jpql, Long.class).getSingleResult();
    }

    private long singleLong(String jpql, Map<String, Object> params) {
        var q = em.createQuery(jpql, Long.class);
        params.forEach(q::setParameter);
        return q.getSingleResult();
    }

    private BigDecimal singleDecimal(String jpql, Map<String, Object> params) {
        var q = em.createQuery(jpql, BigDecimal.class);
        params.forEach(q::setParameter);
        BigDecimal res = q.getSingleResult();
        return res == null ? BigDecimal.ZERO : res;
    }

    private BigDecimal toBigDecimal(Object val) {
        if (val == null) return BigDecimal.ZERO;
        if (val instanceof BigDecimal bd) return bd;
        return new BigDecimal(val.toString());
    }
}
