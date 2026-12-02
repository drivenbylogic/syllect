package com.syllect.intelligence.platform.entity;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class EntityNameNormalizer {

    private static final Set<String> LEGAL_SUFFIXES = Set.of(
            "inc", "incorporated", "llc", "ltd", "limited", "corp", "corporation",
            "co", "company", "plc", "gmbh", "pvt", "private", "llp", "lp", "sa", "ag"
    );

    public String normalizeName(String rawName) {
        if (rawName == null || rawName.isBlank()) {
            return "";
        }
        String cleaned = rawName.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9\\s]", " ")
                .replaceAll("\\s+", " ")
                .trim();

        String withoutSuffixes = Arrays.stream(cleaned.split(" "))
                .filter(token -> !token.isBlank() && !LEGAL_SUFFIXES.contains(token))
                .collect(Collectors.joining(" "));

        return withoutSuffixes.isBlank() ? cleaned : withoutSuffixes;
    }

    public String normalizeDomain(String rawDomain) {
        if (rawDomain == null || rawDomain.isBlank()) {
            return null;
        }
        String d = rawDomain.trim().toLowerCase(Locale.ROOT);
        if (d.startsWith("http://")) {
            d = d.substring(7);
        } else if (d.startsWith("https://")) {
            d = d.substring(8);
        }
        int slash = d.indexOf('/');
        if (slash >= 0) {
            d = d.substring(0, slash);
        }
        if (d.startsWith("www.")) {
            d = d.substring(4);
        }
        return d.isBlank() ? null : d;
    }

    public Set<String> tokenize(String normalizedName) {
        if (normalizedName == null || normalizedName.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(normalizedName.split(" "))
                .filter(t -> !t.isBlank())
                .collect(Collectors.toSet());
    }
}
