
package com.mss.shopsphere_backend.vendor.controller;

import java.net.URI;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import com.mss.shopsphere_backend.vendor.dto.VendorRequest;
import com.mss.shopsphere_backend.vendor.dto.VendorResponse;
import com.mss.shopsphere_backend.vendor.dto.VendorStatusRequest;
import com.mss.shopsphere_backend.vendor.service.VendorService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/vendors")
public class VendorController {

    private final VendorService service;

    public VendorController(VendorService service) {
        this.service = service;
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<VendorResponse> create(
            @Valid @RequestBody VendorRequest request) {

        VendorResponse response = service.create(request);

        return ResponseEntity
                .created(URI.create("/api/v1/vendors/" + response.id()))
                .body(response);
    }

    @GetMapping
    public ResponseEntity<List<VendorResponse>> getAll() {
        return ResponseEntity.ok(service.getAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<VendorResponse> getById(
            @PathVariable Long id) {
        return ResponseEntity.ok(service.getById(id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('VENDOR', 'ADMIN')")
    public ResponseEntity<VendorResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody VendorRequest request) {

        return ResponseEntity.ok(service.update(id, request));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<VendorResponse> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody VendorStatusRequest request) {

        return ResponseEntity.ok(
                service.updateStatus(id, request.status())
        );
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(
            @PathVariable Long id) {

        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
