package com.mss.shopsphere_backend.product.service;

public class ProductVendorNotFoundException extends RuntimeException {

    public ProductVendorNotFoundException(Long id) {
        super("Vendor not found with ID: " + id);
    }
}