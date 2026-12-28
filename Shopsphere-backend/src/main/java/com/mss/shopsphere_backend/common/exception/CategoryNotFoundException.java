
package com.mss.shopsphere_backend.common.exception;

public class CategoryNotFoundException extends RuntimeException {

    public CategoryNotFoundException(Long id) {
        super("Category not found with ID: " + id);
    }
}
