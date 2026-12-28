
package com.mss.shopsphere_backend.inventory.service;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.mss.shopsphere_backend.auth.security.AuthenticatedUserProvider;
import com.mss.shopsphere_backend.inventory.dto.*;
import com.mss.shopsphere_backend.inventory.entity.Inventory;
import com.mss.shopsphere_backend.inventory.repository.InventoryRepository;
import com.mss.shopsphere_backend.product.entity.Product;
import com.mss.shopsphere_backend.product.repository.ProductRepository;

@Service
public class InventoryService {

    private static final Logger log = LoggerFactory.getLogger(InventoryService.class);

    private final InventoryRepository inventoryRepository;
    private final ProductRepository productRepository;
    private final AuthenticatedUserProvider authUser;

    public InventoryService(
            InventoryRepository inventoryRepository,
            ProductRepository productRepository,
            AuthenticatedUserProvider authUser) {
        this.inventoryRepository = inventoryRepository;
        this.productRepository = productRepository;
        this.authUser = authUser;
    }

    // Initialize inventory for an existing product
    @Transactional
    public InventoryResponse initializeInventory(
            Long productId,
            InventoryRequest request) {

        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Product not found"));
        authUser.assertOwnsVendorOrAdmin(product.getVendor().getId());

        if (inventoryRepository.existsByProduct_Id(productId)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Inventory already exists for this product");
        }

        Inventory inventory = new Inventory();
        inventory.setProduct(product);
        inventory.setAvailableQuantity(request.availableQuantity());
        inventory.setLowStockThreshold(request.lowStockThreshold());

        Inventory saved = inventoryRepository.save(inventory);
        log.info("Inventory updated: productId={}, availableQuantity={}, threshold={}",
            productId, saved.getAvailableQuantity(), saved.getLowStockThreshold());
        return mapToResponse(saved);
    }

    // List inventory overview (VENDOR callers are strictly scoped to their own vendorId from SecurityContext)
    @Transactional(readOnly = true)
    public List<InventorySummaryResponse> listInventory(Long vendorId, String filter) {
        Long effectiveVendorId = vendorId;
        if (!authUser.isAdmin()) {
            if (vendorId != null) {
                authUser.assertOwnsVendorOrAdmin(vendorId);
            }
            effectiveVendorId = authUser.currentVendorId();
            if (effectiveVendorId == null) {
                authUser.assertOwnsVendorOrAdmin(null);
            }
        }

        String normalizedFilter = filter == null ? "ALL" : filter.trim().toUpperCase();

        return inventoryRepository.findAllWithProductDetails(effectiveVendorId)
                .stream()
                .filter(inv -> {
                    int qty = inv.getAvailableQuantity();
                    int threshold = inv.getLowStockThreshold();
                    return switch (normalizedFilter) {
                        case "LOW" -> qty > 0 && qty <= threshold;
                        case "OUT" -> qty == 0;
                        case "ALERT" -> qty <= threshold;
                        default -> true;
                    };
                })
                .map(inv -> {
                    var p = inv.getProduct();
                    int qty = inv.getAvailableQuantity();
                    int threshold = inv.getLowStockThreshold();
                    return new InventorySummaryResponse(
                            inv.getId(),
                            p.getId(),
                            p.getName(),
                            p.getSku(),
                            p.getVendor().getId(),
                            p.getVendor().getBusinessName(),
                            p.getCategory().getId(),
                            p.getCategory().getName(),
                            p.getStatus().name(),
                            qty,
                            threshold,
                            qty <= threshold,
                            qty == 0,
                            inv.getUpdatedAt()
                    );
                })
                .toList();
    }

    // Retrieve inventory by product ID
    @Transactional(readOnly = true)
    public InventoryResponse getInventory(Long productId) {

        Inventory inventory = inventoryRepository
                .findByProduct_Id(productId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Inventory not found for product: " + productId));

        return mapToResponse(inventory);
    }

    // Set the current physical stock quantity
    @Transactional
    public InventoryResponse updateInventory(
            Long productId,
            InventoryRequest request) {

        Inventory inventory = getInventoryForUpdate(productId);
        authUser.assertOwnsVendorOrAdmin(inventory.getProduct().getVendor().getId());

        inventory.setAvailableQuantity(request.availableQuantity());
        inventory.setLowStockThreshold(request.lowStockThreshold());

        Inventory saved = inventoryRepository.save(inventory);
        log.info("Inventory updated: productId={}, availableQuantity={}, threshold={}",
            productId, saved.getAvailableQuantity(), saved.getLowStockThreshold());
        return mapToResponse(saved);
    }

    // Increase or decrease stock safely
    @Transactional
    public InventoryResponse adjustStock(
            Long productId,
            StockAdjustmentRequest request) {

        Inventory inventory = getInventoryForUpdate(productId);
        authUser.assertOwnsVendorOrAdmin(inventory.getProduct().getVendor().getId());

        int currentStock = inventory.getAvailableQuantity();
        int quantity = request.quantity();

        if (request.type() == StockAdjustmentType.INCREASE) {

            if (quantity > Integer.MAX_VALUE - currentStock) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Stock quantity exceeds the allowed limit");
            }

            inventory.setAvailableQuantity(currentStock + quantity);

        } else {

            if (currentStock < quantity) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Insufficient stock. Available quantity: "
                                + currentStock);
            }

            inventory.setAvailableQuantity(currentStock - quantity);
        }

        Inventory saved = inventoryRepository.save(inventory);
        log.info("Inventory adjusted: productId={}, type={}, delta={}, newQuantity={}",
            productId, request.type(), quantity, saved.getAvailableQuantity());
        return mapToResponse(saved);
    }

    private Inventory getInventoryForUpdate(Long productId) {
        return inventoryRepository.findByProductIdForUpdate(productId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Inventory not found for product: " + productId));
    }

    private InventoryResponse mapToResponse(Inventory inventory) {

        int quantity = inventory.getAvailableQuantity();
        int threshold = inventory.getLowStockThreshold();

        return new InventoryResponse(
                inventory.getId(),
                inventory.getProduct().getId(),
                quantity,
                threshold,
                quantity <= threshold,
                inventory.getCreatedAt(),
                inventory.getUpdatedAt()
        );
    }
}
