package com.syllect.intelligence.acquisition.adapter;

public record ProspectCandidate(
        String name,
        String url,
        String domain,
        String phone,
        String email,
        String address,
        String websiteUrl,
        String snippet,
        String adapterId,
        boolean noWebsiteSignal) {
}
