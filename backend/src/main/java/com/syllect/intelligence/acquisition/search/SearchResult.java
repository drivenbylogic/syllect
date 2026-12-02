package com.syllect.intelligence.acquisition.search;

public record SearchResult(
        String title,
        String url,
        String snippet,
        String domain,
        int rank,
        String providerId) {
}
