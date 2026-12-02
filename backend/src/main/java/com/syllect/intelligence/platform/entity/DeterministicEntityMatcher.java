package com.syllect.intelligence.platform.entity;

import com.syllect.intelligence.infrastructure.persistence.EntityAliasEntity;
import com.syllect.intelligence.infrastructure.persistence.EntityIdentifierEntity;
import com.syllect.intelligence.infrastructure.persistence.EntityRecord;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Deterministic organization entity matcher using normalized name, domain, identifiers, aliases, and location hints.
 */
@Component
public class DeterministicEntityMatcher {

    public static final double CANDIDATE_THRESHOLD = 0.60;

    private final EntityNameNormalizer normalizer;

    public DeterministicEntityMatcher(EntityNameNormalizer normalizer) {
        this.normalizer = normalizer;
    }

    public MatchScore score(
            EntityRecord candidate,
            List<EntityIdentifierEntity> candidateIds,
            EntityRecord existing,
            List<EntityAliasEntity> existingAliases,
            List<EntityIdentifierEntity> existingIds) {
        double score = 0.0;
        List<String> reasons = new ArrayList<>();

        // 1. Domain match or conflict
        String d1 = normalizer.normalizeDomain(candidate.getPrimaryDomain());
        String d2 = normalizer.normalizeDomain(existing.getPrimaryDomain());
        boolean conflictingDomains = d1 != null && d2 != null && !d1.equals(d2);
        if (d1 != null && d1.equals(d2)) {
            score = Math.max(score, 0.92);
            reasons.add("exact_domain:" + d1);
        }

        // 2. Shared external identifier
        for (EntityIdentifierEntity cid : candidateIds) {
            for (EntityIdentifierEntity eid : existingIds) {
                if (cid.getIdType().equalsIgnoreCase(eid.getIdType())
                        && cid.getNormalizedValue().equals(eid.getNormalizedValue())) {
                    score = Math.max(score, 0.95);
                    reasons.add("identifier_match:" + cid.getIdType());
                }
            }
        }

        // 3. Normalized name / alias match
        String n1 = candidate.getNormalizedName();
        String n2 = existing.getNormalizedName();
        if (!n1.isBlank() && n1.equals(n2)) {
            double nameScore = 0.85;
            if (conflictingDomains) {
                nameScore -= 0.30;
                reasons.add("conflicting_domain_penalty");
            }
            if (locationsConflict(candidate.getLocationHint(), existing.getLocationHint())) {
                nameScore -= 0.30;
                reasons.add("conflicting_location_penalty");
            } else if (locationsMatch(candidate.getLocationHint(), existing.getLocationHint())) {
                nameScore = Math.min(0.96, nameScore + 0.08);
                reasons.add("location_match");
            }
            score = Math.max(score, nameScore);
            reasons.add("exact_normalized_name");
        } else {
            boolean aliasMatched = existingAliases.stream()
                    .anyMatch(a -> a.getNormalizedAlias().equals(n1));
            if (aliasMatched) {
                double aliasScore = conflictingDomains ? 0.50 : 0.80;
                score = Math.max(score, aliasScore);
                reasons.add("alias_match");
            } else {
                double jaccard = jaccardSimilarity(normalizer.tokenize(n1), normalizer.tokenize(n2));
                if (jaccard >= 0.65) {
                    double simScore = conflictingDomains ? jaccard * 0.5 : 0.60 + (jaccard - 0.65) * 0.4;
                    score = Math.max(score, simScore);
                    reasons.add(String.format(Locale.ROOT, "name_similarity:%.2f", jaccard));
                }
            }
        }

        return new MatchScore(Math.max(0.0, Math.min(1.0, score)), reasons);
    }

    private boolean locationsMatch(String l1, String l2) {
        if (l1 == null || l1.isBlank() || l2 == null || l2.isBlank()) {
            return false;
        }
        return l1.trim().equalsIgnoreCase(l2.trim());
    }

    private boolean locationsConflict(String l1, String l2) {
        if (l1 == null || l1.isBlank() || l2 == null || l2.isBlank()) {
            return false;
        }
        String a = l1.trim().toLowerCase(Locale.ROOT);
        String b = l2.trim().toLowerCase(Locale.ROOT);
        return !a.equals(b) && !a.contains(b) && !b.contains(a);
    }

    private double jaccardSimilarity(Set<String> a, Set<String> b) {
        if (a.isEmpty() || b.isEmpty()) {
            return 0.0;
        }
        Set<String> intersection = new HashSet<>(a);
        intersection.retainAll(b);
        Set<String> union = new HashSet<>(a);
        union.addAll(b);
        return (double) intersection.size() / union.size();
    }

    public record MatchScore(double score, List<String> reasons) {
    }
}
