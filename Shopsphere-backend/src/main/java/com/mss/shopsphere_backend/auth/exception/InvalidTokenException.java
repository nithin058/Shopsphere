package com.mss.shopsphere_backend.auth.exception;

/**
 * Thrown when a JWT access or refresh token is missing, malformed, expired,
 * revoked, reused, or has an unexpected signature/issuer/type.
 */
public class InvalidTokenException extends RuntimeException {

    public InvalidTokenException(String message) {
        super(message);
    }
}
