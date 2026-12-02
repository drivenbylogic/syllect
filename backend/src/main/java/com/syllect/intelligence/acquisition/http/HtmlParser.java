package com.syllect.intelligence.acquisition.http;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Component;

@Component
public class HtmlParser {

    private static final int MAX_EXCERPT_CHARS = 2000;
    private static final int MAX_LINKS = 100;

    public HtmlParseResult parse(byte[] bodyBytes, String baseUrl) {
        String html = new String(bodyBytes, StandardCharsets.UTF_8);
        Document doc = Jsoup.parse(html, baseUrl);

        String title = doc.title() != null ? doc.title().trim() : "";
        String canonical = "";
        Element canonicalEl = doc.selectFirst("link[rel=canonical]");
        if (canonicalEl != null) {
            canonical = canonicalEl.absUrl("href");
            if (canonical.isBlank()) {
                canonical = canonicalEl.attr("href").trim();
            }
        }

        String metaDescription = "";
        Element descEl = doc.selectFirst("meta[name=description], meta[property=og:description]");
        if (descEl != null) {
            metaDescription = descEl.attr("content").trim();
        }

        Map<String, String> metadata = new LinkedHashMap<>();
        if (!metaDescription.isBlank()) {
            metadata.put("description", metaDescription);
        }
        String htmlLang = doc.selectFirst("html") != null ? doc.selectFirst("html").attr("lang").trim() : "";
        if (!htmlLang.isBlank()) {
            metadata.put("lang", htmlLang);
        }

        String bodyText = doc.body() != null ? doc.body().text().trim() : "";
        String excerpt = bodyText.length() > MAX_EXCERPT_CHARS
                ? bodyText.substring(0, MAX_EXCERPT_CHARS)
                : bodyText;

        Set<String> linkSet = new LinkedHashSet<>();
        for (Element anchor : doc.select("a[href]")) {
            String abs = anchor.absUrl("href").trim();
            if (!abs.isBlank() && (abs.startsWith("http://") || abs.startsWith("https://"))) {
                linkSet.add(abs);
                if (linkSet.size() >= MAX_LINKS) {
                    break;
                }
            }
        }

        boolean needsBrowser = detectBrowserFallbackNeed(doc, bodyText);
        return new HtmlParseResult(
                title,
                canonical,
                metaDescription,
                excerpt,
                new ArrayList<>(linkSet),
                metadata,
                needsBrowser
        );
    }

    private boolean detectBrowserFallbackNeed(Document doc, String bodyText) {
        if (bodyText.length() >= 120) {
            return false;
        }
        boolean hasSpaRoot = doc.selectFirst("#root, #app, #__next") != null;
        boolean hasScriptTags = !doc.select("script[src]").isEmpty();
        boolean hasNoscriptWarning = doc.select("noscript").text().toLowerCase().contains("javascript");
        return hasNoscriptWarning || (hasSpaRoot && hasScriptTags);
    }
}
