package com.mss.shopsphere_backend.product.service;

public class ProductCategoryNotFoundException extends RuntimeException {

    public ProductCategoryNotFoundException(Long id) {
        super("Category not found with ID: " + id);
    }
}