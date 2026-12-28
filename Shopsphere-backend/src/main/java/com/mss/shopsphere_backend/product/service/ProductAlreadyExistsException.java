package com.mss.shopsphere_backend.product.service;

public class ProductAlreadyExistsException extends RuntimeException {

    public ProductAlreadyExistsException(String sku) {
        super("A product already exists with SKU: " + sku);
    }
}