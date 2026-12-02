package com.syllect.intelligence.platform.capability;

public class CapabilityExecutionException extends RuntimeException {

    private final boolean retryable;

    public CapabilityExecutionException(String message, boolean retryable) {
        super(message);
        this.retryable = retryable;
    }

    public CapabilityExecutionException(String message, boolean retryable, Throwable cause) {
        super(message, cause);
        this.retryable = retryable;
    }

    public boolean isRetryable() {
        return retryable;
    }
}
