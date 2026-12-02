package com.syllect.intelligence.acquisition.browser;

public record BrowserFetchResult(
        String finalUrl,
        int statusCode,
        String htmlContent,
        String contentHashSha256) {
}
