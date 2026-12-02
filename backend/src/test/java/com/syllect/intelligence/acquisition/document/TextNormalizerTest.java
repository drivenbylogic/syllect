package com.syllect.intelligence.acquisition.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TextNormalizerTest {

    private final TextNormalizer normalizer = new TextNormalizer();

    @Test
    void normalizesWhitespaceAndUnicode() {
        String raw = "  Hello\u00A0\u00A0World \r\n\r\n\r\n   Second\t\tParagraph  ";
        assertEquals("Hello World\n\nSecond Paragraph", normalizer.normalizeText(raw));
    }

    @Test
    void normalizesDatesAndUrls() {
        assertEquals("2026-12-02", normalizer.normalizeIsoDate("December 2, 2026").orElseThrow());
        assertEquals("2026-03-15", normalizer.normalizeIsoDate("2026/03/15").orElseThrow());
        assertTrue(normalizer.normalizeIsoDate("not a date").isEmpty());

        assertEquals("https://example.com/contact",
                normalizer.normalizeUrl("https://example.com/about/../contact").orElseThrow());
        assertTrue(normalizer.normalizeUrl("relative/path").isEmpty());
    }
}
