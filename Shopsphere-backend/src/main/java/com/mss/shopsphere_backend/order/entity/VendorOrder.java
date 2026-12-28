
package com.mss.shopsphere_backend.order.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.mss.shopsphere_backend.vendor.entity.Vendor;

import jakarta.persistence.*;

@Entity
@Table(
    name = "vendor_orders",
    uniqueConstraints = @UniqueConstraint(
        name = "uk_order_vendor",
        columnNames = {"order_id", "vendor_id"}
    )
)
public class VendorOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vendor_id", nullable = false)
    private Vendor vendor;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal subtotal;

    @Enumerated(EnumType.STRING)
    @Column(name = "vendor_order_status", nullable = false)
    private VendorOrderStatus vendorOrderStatus = VendorOrderStatus.PENDING;

    @OneToMany(
        mappedBy = "vendorOrder",
        cascade = CascadeType.ALL,
        orphanRemoval = true
    )
    private List<OrderItem> items = new ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public void addItem(OrderItem item) {
        items.add(item);
        item.setVendorOrder(this);
    }

    public Long getId() { return id; }
    public Order getOrder() { return order; }
    public Vendor getVendor() { return vendor; }
    public BigDecimal getSubtotal() { return subtotal; }
    public VendorOrderStatus getVendorOrderStatus() { return vendorOrderStatus; }
    public List<OrderItem> getItems() { return items; }

    public void setOrder(Order order) { this.order = order; }
    public void setVendor(Vendor vendor) { this.vendor = vendor; }
    public void setSubtotal(BigDecimal subtotal) { this.subtotal = subtotal; }
    public void setVendorOrderStatus(VendorOrderStatus status) {
        this.vendorOrderStatus = status;
    }
}
