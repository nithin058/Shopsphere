
package com.mss.shopsphere_backend.vendor.service;

public class VendorNotFoundException extends RuntimeException {

    public VendorNotFoundException(Long id) {
        super("Vendor not found with ID: " + id);
    }
}
