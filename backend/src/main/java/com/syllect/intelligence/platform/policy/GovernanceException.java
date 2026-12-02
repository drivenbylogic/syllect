package com.syllect.intelligence.platform.policy;

import org.springframework.http.HttpStatus;

public class GovernanceException extends RuntimeException {
    private final HttpStatus status;

    public GovernanceException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
