package com.mss.shopsphere_backend.auth.exception;

/**
 * Thrown when a password-reset OTP or reset token is invalid, expired,
 * locked out due to excessive attempts, or already consumed.
 */
public class InvalidOtpException extends RuntimeException {

    public InvalidOtpException(String message) {
        super(message);
    }
}
