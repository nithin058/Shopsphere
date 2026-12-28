package com.mss.shopsphere_backend.product.service;

/**
 * Thrown when an uploaded product image fails security or validation checks
 * (empty, oversized, disallowed extension/MIME, magic-byte mismatch, corrupted content, or max count exceeded).
 */
public class InvalidImageException extends RuntimeException {

    public InvalidImageException(String message) {
        super(message);
    }
}
