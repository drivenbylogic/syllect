package com.syllect.intelligence.acquisition.http;

import java.util.List;
import java.util.Map;

public record HtmlParseResult(
        String title,
        String canonicalUrl,
        String metaDescription,
        String textExcerpt,
        List<String> links,
        Map<String, String> metadata,
        boolean needsBrowserRendering) {
}
