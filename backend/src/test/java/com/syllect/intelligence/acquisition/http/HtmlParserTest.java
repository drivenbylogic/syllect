package com.syllect.intelligence.acquisition.http;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class HtmlParserTest {

    private final HtmlParser parser = new HtmlParser();

    @Test
    void extractsTitleCanonicalMetadataAndLinksFromStaticHtml() {
        String html = """
                <html lang="en">
                  <head>
                    <title>Acme Logistics</title>
                    <link rel="canonical" href="https://acme.example/home" />
                    <meta name="description" content="Enterprise freight automation" />
                  </head>
                  <body>
                    <main>
                      Acme Logistics provides regional freight software, automated dispatch, and warehouse
                      analytics for mid-sized carriers across North America and Europe.
                    </main>
                    <a href="/contact">Contact</a>
                  </body>
                </html>
                """;

        HtmlParseResult result = parser.parse(html.getBytes(StandardCharsets.UTF_8), "https://acme.example/");
        assertEquals("Acme Logistics", result.title());
        assertEquals("https://acme.example/home", result.canonicalUrl());
        assertEquals("Enterprise freight automation", result.metaDescription());
        assertTrue(result.textExcerpt().contains("Acme Logistics provides"));
        assertTrue(result.links().contains("https://acme.example/contact"));
        assertFalse(result.needsBrowserRendering());
    }

    @Test
    void detectsBrowserRenderingNeedForJsGatedSpaShell() {
        String html = """
                <html>
                  <head><title>App</title><script src="/bundle.js"></script></head>
                  <body>
                    <div id="root"></div>
                    <noscript>You need to enable JavaScript to run this app.</noscript>
                  </body>
                </html>
                """;

        HtmlParseResult result = parser.parse(html.getBytes(StandardCharsets.UTF_8), "https://spa.example/");
        assertTrue(result.needsBrowserRendering());
    }
}
