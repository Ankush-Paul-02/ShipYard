package com.example.shipyard.domain.exception;

public class DeploymentException extends RuntimeException {
    public DeploymentException(String message, Throwable cause) {
        super(message, cause);
    }

    public DeploymentException(String message) {
        super(message);
    }
}
