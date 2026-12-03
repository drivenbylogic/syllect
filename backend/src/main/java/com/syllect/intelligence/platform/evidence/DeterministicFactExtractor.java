package com.syllect.intelligence.platform.evidence;

import com.syllect.intelligence.infrastructure.persistence.DocumentSectionEntity;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Extracts high-signal contact, geography, industry, and digital capability facts
 * deterministically from normalized document sections at zero AI cost.
 */
@Component
public class DeterministicFactExtractor {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("\\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}\\b");
    private static final Pattern PHONE_PATTERN =
            Pattern.compile("(?:\\+91[\\s-]?)?[6-9]\\d{9}\\b|\\b0\\d{2,4}[\\s-]?\\d{6,8}\\b");

    private static final List<String> GEOGRAPHY_TERMS = List.of(
            "tamil nadu", "tamilnadu", "chennai", "coimbatore", "madurai",
            "trichy", "tiruchirappalli", "salem", "erode", "tiruppur",
            "hosur", "vellore", "kanchipuram", "thanjavur", "thoothukudi", "india"
    );

    private static final List<String> INDUSTRY_TERMS = List.of(
            "dental clinic", "dental", "dentist", "orthodontic", "implant",
            "automotive", "garage", "auto works", "car service", "car repair",
            "workshop", "spare parts", "clinic", "hospital", "healthcare"
    );

    private static final List<String> DIGITAL_SIGNAL_TERMS = List.of(
            "book appointment", "online booking", "appointment", "whatsapp",
            "calendly", "wordpress", "wix", "instagram", "facebook"
    );

    public List<FactCandidate> extract(List<DocumentSectionEntity> sections) {
        List<FactCandidate> candidates = new ArrayList<>();
        Set<String> seenKeys = new LinkedHashSet<>();

        int emailCount = 0;
        int phoneCount = 0;
        int signalCount = 0;
        boolean foundGeo = false;
        boolean foundIndustry = false;

        for (DocumentSectionEntity sec : sections) {
            String text = sec.getNormalizedText();
            if (text == null || text.isBlank()) {
                continue;
            }
            String lower = text.toLowerCase(Locale.ROOT);
            String locator = sec.getLocator();

            if (emailCount < 2) {
                Matcher emailMatcher = EMAIL_PATTERN.matcher(text);
                while (emailMatcher.find() && emailCount < 2) {
                    String email = emailMatcher.group();
                    String emailLower = email.toLowerCase(Locale.ROOT);
                    if (emailLower.endsWith(".png") || emailLower.endsWith(".jpg")
                            || emailLower.endsWith(".jpeg") || emailLower.endsWith(".svg")
                            || emailLower.endsWith(".webp") || emailLower.endsWith("example.com")) {
                        continue;
                    }
                    if (seenKeys.add("business_email:" + emailLower)) {
                        candidates.add(new FactCandidate(
                                "business_email", email, locator, snippetAround(text, emailMatcher.start(), emailMatcher.end())));
                        emailCount++;
                    }
                }
            }

            if (phoneCount < 2) {
                Matcher phoneMatcher = PHONE_PATTERN.matcher(text);
                while (phoneMatcher.find() && phoneCount < 2) {
                    String phone = phoneMatcher.group().trim();
                    String normalized = phone.replaceAll("\\s+", "");
                    if (seenKeys.add("phone:" + normalized)) {
                        candidates.add(new FactCandidate(
                                "phone", phone, locator, snippetAround(text, phoneMatcher.start(), phoneMatcher.end())));
                        phoneCount++;
                    }
                }
            }

            if (!foundGeo) {
                for (String geo : GEOGRAPHY_TERMS) {
                    int idx = lower.indexOf(geo);
                    if (idx >= 0) {
                        String matched = text.substring(idx, idx + geo.length());
                        if (seenKeys.add("geography:" + geo)) {
                            candidates.add(new FactCandidate(
                                    "geography", matched, locator, snippetAround(text, idx, idx + geo.length())));
                            foundGeo = true;
                            break;
                        }
                    }
                }
            }

            if (!foundIndustry) {
                for (String ind : INDUSTRY_TERMS) {
                    int idx = lower.indexOf(ind);
                    if (idx >= 0) {
                        String matched = text.substring(idx, idx + ind.length());
                        if (seenKeys.add("industry:" + ind)) {
                            candidates.add(new FactCandidate(
                                    "industry", matched, locator, snippetAround(text, idx, idx + ind.length())));
                            foundIndustry = true;
                            break;
                        }
                    }
                }
            }

            if (signalCount < 2) {
                for (String sig : DIGITAL_SIGNAL_TERMS) {
                    int idx = lower.indexOf(sig);
                    if (idx >= 0 && seenKeys.add("digital_signal:" + sig)) {
                        String matched = text.substring(idx, idx + sig.length());
                        candidates.add(new FactCandidate(
                                "digital_signal", matched, locator, snippetAround(text, idx, idx + sig.length())));
                        signalCount++;
                        if (signalCount >= 2) {
                            break;
                        }
                    }
                }
            }
        }
        return candidates;
    }

    private String snippetAround(String text, int start, int end) {
        int s = Math.max(0, start - 30);
        int e = Math.min(text.length(), end + 30);
        return text.substring(s, e).trim();
    }

    public record FactCandidate(String predicate, String value, String locator, String excerpt) {
    }
}
