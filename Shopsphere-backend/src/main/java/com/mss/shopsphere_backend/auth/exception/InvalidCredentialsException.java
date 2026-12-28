package com.mss.shopsphere_backend.auth.exception;

/**
 * Intentionally uses a generic message to avoid revealing whether an email is registered.
 */
public class InvalidCredentialsException extends RuntimeException {
    public InvalidCredentialsException() {
        super("Invalid email or password.");
    }
}
