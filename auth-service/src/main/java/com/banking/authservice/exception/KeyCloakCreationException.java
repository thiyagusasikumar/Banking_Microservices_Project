package com.banking.authservice.exception;

public class KeyCloakCreationException extends RuntimeException{
    private final boolean retryable;

    public KeyCloakCreationException(String message) {
        super(message);
        this.retryable = false;
    }

    public KeyCloakCreationException(String message, Throwable cause) {
        this(message, cause, false);
    }

    public KeyCloakCreationException(String message, Throwable cause, boolean retryable) {
        super(message, cause);
        this.retryable = retryable;
    }

    public boolean isRetryable() {
        return retryable;
    }
}
