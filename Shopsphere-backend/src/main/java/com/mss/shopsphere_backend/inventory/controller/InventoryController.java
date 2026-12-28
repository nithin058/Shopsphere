
package com.mss.shopsphere_backend.inventory.controller;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import com.mss.shopsphere_backend.inventory.dto.*;
import com.mss.shopsphere_backend.inventory.service.InventoryService;

@RestController
@RequestMapping("/api/v1/inventory")
public class InventoryController {

    private final InventoryService inventoryService;

    public InventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    // List all inventory records (supports optional vendorId and filter=ALL|LOW|OUT|ALERT)
    @GetMapping
    @PreAuthorize("hasAnyRole('VENDOR', 'ADMIN')")
    public ResponseEntity<List<InventorySummaryResponse>> listInventory(
            @RequestParam(required = false) Long vendorId,
            @RequestParam(defaultValue = "ALL") String filter) {

        return ResponseEntity.ok(
                inventoryService.listInventory(vendorId, filter));
    }

    // Initialize inventory
    @PostMapping("/products/{productId}")
    @PreAuthorize("hasAnyRole('VENDOR', 'ADMIN')")
    public ResponseEntity<InventoryResponse> initializeInventory(
            @PathVariable Long productId,
            @Valid @RequestBody InventoryRequest request) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(inventoryService.initializeInventory(
                        productId, request));
    }

    // Get inventory
    @GetMapping("/products/{productId}")
    public ResponseEntity<InventoryResponse> getInventory(
            @PathVariable Long productId) {

        return ResponseEntity.ok(
                inventoryService.getInventory(productId));
    }

    // Set exact stock quantity
    @PutMapping("/products/{productId}/stock")
    @PreAuthorize("hasAnyRole('VENDOR', 'ADMIN')")
    public ResponseEntity<InventoryResponse> updateInventory(
            @PathVariable Long productId,
            @Valid @RequestBody InventoryRequest request) {

        return ResponseEntity.ok(
                inventoryService.updateInventory(productId, request));
    }

    // Increase or decrease stock
    @PatchMapping("/products/{productId}/stock")
    @PreAuthorize("hasAnyRole('VENDOR', 'ADMIN')")
    public ResponseEntity<InventoryResponse> adjustStock(
            @PathVariable Long productId,
            @Valid @RequestBody StockAdjustmentRequest request) {

        return ResponseEntity.ok(
                inventoryService.adjustStock(productId, request));
    }
}
