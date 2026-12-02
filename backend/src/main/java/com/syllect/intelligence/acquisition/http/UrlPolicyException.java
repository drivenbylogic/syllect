package com.syllect.intelligence.acquisition.http;

public class UrlPolicyException extends RuntimeException {

    public UrlPolicyException(String message) {
        super(message);
    }

    public UrlPolicyException(String message, Throwable cause) {
        super(message, cause);
    }
}
