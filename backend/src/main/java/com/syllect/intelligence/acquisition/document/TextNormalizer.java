package com.syllect.intelligence.acquisition.document;

import java.net.URI;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Normalizes Unicode, whitespace, URLs, and common unambiguous dates.
 */
@Component
public class TextNormalizer {

    private static final Pattern MULTI_SPACE = Pattern.compile("[ \\t\\x0B\\f\\r]+");
    private static final Pattern MULTI_NEWLINE = Pattern.compile("\\n{3,}");
    private static final List<DateTimeFormatter> DATE_FORMATTERS = List.of(
            DateTimeFormatter.ISO_LOCAL_DATE,
            DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("yyyy/MM/dd", Locale.ENGLISH)
    );

    public String normalizeText(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        String nfc = Normalizer.normalize(raw, Normalizer.Form.NFC)
                .replace("\r\n", "\n")
                .replace('\r', '\n')
                .replace('\u00A0', ' ');
        String collapsedSpaces = MULTI_SPACE.matcher(nfc).replaceAll(" ")
                .replaceAll(" *\\n *", "\n");
        String collapsedNewlines = MULTI_NEWLINE.matcher(collapsedSpaces).replaceAll("\n\n");
        return collapsedNewlines.trim();
    }

    public Optional<String> normalizeIsoDate(String rawDate) {
        if (rawDate == null || rawDate.isBlank()) {
            return Optional.empty();
        }
        String trimmed = normalizeText(rawDate);
        for (DateTimeFormatter formatter : DATE_FORMATTERS) {
            try {
                LocalDate parsed = LocalDate.parse(trimmed, formatter);
                return Optional.of(parsed.format(DateTimeFormatter.ISO_LOCAL_DATE));
            } catch (DateTimeParseException ignored) {
            }
        }
        return Optional.empty();
    }

    public Optional<String> normalizeUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            return Optional.empty();
        }
        try {
            URI uri = new URI(rawUrl.trim()).normalize();
            if (uri.getScheme() == null || uri.getHost() == null) {
                return Optional.empty();
            }
            return Optional.of(uri.toString());
        } catch (Exception e) {
            return Optional.empty();
        }
    }
}
