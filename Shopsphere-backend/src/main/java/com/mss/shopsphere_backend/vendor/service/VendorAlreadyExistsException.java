
package com.mss.shopsphere_backend.vendor.service;

public class VendorAlreadyExistsException extends RuntimeException {

    public VendorAlreadyExistsException(String email) {
        super("A vendor already exists with email: " + email);
    }
}
