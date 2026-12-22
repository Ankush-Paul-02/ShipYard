package com.example.shipyard.core.exception;

public class DuplicateSubdomainException extends RuntimeException {
    public DuplicateSubdomainException(String subdomain) {
        super("Subdomain is already taken: " + subdomain);
    }
}