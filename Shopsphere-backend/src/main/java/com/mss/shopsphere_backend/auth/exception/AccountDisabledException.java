package com.mss.shopsphere_backend.auth.exception;

public class AccountDisabledException extends RuntimeException {
    public AccountDisabledException() {
        super("This account has been disabled. Please contact support.");
    }
}
