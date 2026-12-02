package com.syllect.intelligence.platform.ai;

public class AiGatewayException extends RuntimeException {

    private final boolean retryable;

    public AiGatewayException(String message, boolean retryable) {
        super(message);
        this.retryable = retryable;
    }

    public AiGatewayException(String message, boolean retryable, Throwable cause) {
        super(message, cause);
        this.retryable = retryable;
    }

    public boolean isRetryable() {
        return retryable;
    }
}
