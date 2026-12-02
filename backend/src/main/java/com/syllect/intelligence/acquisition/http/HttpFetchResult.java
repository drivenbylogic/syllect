package com.syllect.intelligence.acquisition.http;

public record HttpFetchResult(
        String finalUrl,
        int statusCode,
        String contentType,
        byte[] body,
        String contentHashSha256) {
}
