package com.syllect.intelligence.acquisition.document;

import com.syllect.intelligence.infrastructure.persistence.DocumentEntity;
import com.syllect.intelligence.infrastructure.persistence.DocumentSectionEntity;
import com.syllect.intelligence.platform.capability.CapabilityExecutionException;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Deterministic Phase 4 structured extractor with output schema validation.
 * AI-backed extraction is introduced in Phase 6.
 */
@Component
public class DeterministicStructuredExtractor {

    private static final Pattern BUSINESS_EMAIL = Pattern.compile(
            "\\b([a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,})\\b");
    private static final Pattern ISO_OR_WRITTEN_DATE = Pattern.compile(
            "\\b(\\d{4}-\\d{2}-\\d{2}|(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]* \\d{1,2}, \\d{4})\\b");

    private final TextNormalizer textNormalizer;

    public DeterministicStructuredExtractor(TextNormalizer textNormalizer) {
        this.textNormalizer = textNormalizer;
    }

    public Map<String, Object> extract(
            DocumentEntity document,
            List<DocumentSectionEntity> sections,
            String schemaName) {
        String effectiveSchema = (schemaName == null || schemaName.isBlank()) ? "general" : schemaName.trim();
        if (!"general".equals(effectiveSchema) && !"organization-profile".equals(effectiveSchema)) {
            throw new CapabilityExecutionException("Unsupported extraction schema: " + effectiveSchema, false);
        }

        Set<String> headings = new LinkedHashSet<>();
        Set<String> emails = new LinkedHashSet<>();
        Set<String> normalizedDates = new LinkedHashSet<>();

        for (DocumentSectionEntity section : sections) {
            if (section.getHeading() != null && !section.getHeading().isBlank()) {
                headings.add(section.getHeading());
            }
            Matcher emailMatcher = BUSINESS_EMAIL.matcher(section.getNormalizedText());
            while (emailMatcher.find() && emails.size() < 25) {
                emails.add(emailMatcher.group(1).toLowerCase(Locale.ROOT));
            }
            Matcher dateMatcher = ISO_OR_WRITTEN_DATE.matcher(section.getNormalizedText());
            while (dateMatcher.find() && normalizedDates.size() < 25) {
                textNormalizer.normalizeIsoDate(dateMatcher.group(1)).ifPresent(normalizedDates::add);
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("schema", effectiveSchema);
        result.put("extractor", "deterministic-v1");
        result.put("title", document.getTitle() != null ? document.getTitle() : "");
        result.put("sectionCount", sections.size());
        result.put("headings", List.copyOf(headings));
        result.put("emails", List.copyOf(emails));
        result.put("dates", List.copyOf(normalizedDates));
        validateOutputSchema(result);
        return result;
    }

    private void validateOutputSchema(Map<String, Object> output) {
        if (!(output.get("schema") instanceof String)
                || !(output.get("headings") instanceof List<?>)
                || !(output.get("emails") instanceof List<?>)
                || !(output.get("dates") instanceof List<?>)) {
            throw new CapabilityExecutionException("Extracted payload failed schema validation", false);
        }
    }
}
