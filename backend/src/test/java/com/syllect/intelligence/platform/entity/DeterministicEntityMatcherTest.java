package com.syllect.intelligence.platform.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.syllect.intelligence.infrastructure.persistence.EntityIdentifierEntity;
import com.syllect.intelligence.infrastructure.persistence.EntityRecord;
import com.syllect.intelligence.platform.entity.DeterministicEntityMatcher.MatchScore;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DeterministicEntityMatcherTest {

    private final EntityNameNormalizer normalizer = new EntityNameNormalizer();
    private final DeterministicEntityMatcher matcher = new DeterministicEntityMatcher(normalizer);

    @Test
    void matchesSameOrganizationAcrossLegalSuffixesAndDomain() {
        assertEquals("acme logistics", normalizer.normalizeName("Acme Logistics Inc."));
        assertEquals("acme logistics", normalizer.normalizeName("Acme Logistics Pvt. Ltd."));

        EntityRecord a = new EntityRecord(
                UUID.randomUUID(), UUID.randomUUID(), EntityType.ORGANIZATION,
                "Acme Logistics Inc.", "acme logistics", "acme.example", "Chicago, US");
        EntityRecord b = new EntityRecord(
                UUID.randomUUID(), UUID.randomUUID(), EntityType.ORGANIZATION,
                "Acme Logistics Ltd", "acme logistics", "www.acme.example", "Chicago, US");

        MatchScore score = matcher.score(a, List.of(), b, List.of(), List.of());
        assertTrue(score.score() >= 0.90);
        assertTrue(score.reasons().contains("exact_domain:acme.example"));
    }

    @Test
    void penalizesFalsePositivesWithConflictingDomainsAndLocations() {
        EntityRecord a = new EntityRecord(
                UUID.randomUUID(), UUID.randomUUID(), EntityType.ORGANIZATION,
                "Apex Systems", "apex systems", "apex-us.example", "Austin, US");
        EntityRecord b = new EntityRecord(
                UUID.randomUUID(), UUID.randomUUID(), EntityType.ORGANIZATION,
                "Apex Systems", "apex systems", "apex-uk.example", "London, UK");

        MatchScore score = matcher.score(a, List.of(), b, List.of(), List.of());
        assertTrue(score.score() < DeterministicEntityMatcher.CANDIDATE_THRESHOLD);
        assertTrue(score.reasons().contains("conflicting_domain_penalty"));
        assertTrue(score.reasons().contains("conflicting_location_penalty"));
    }

    @Test
    void matchesBySharedExternalIdentifier() {
        EntityRecord a = new EntityRecord(
                UUID.randomUUID(), UUID.randomUUID(), EntityType.ORGANIZATION,
                "Alpha One", "alpha one", null, null);
        EntityRecord b = new EntityRecord(
                UUID.randomUUID(), UUID.randomUUID(), EntityType.ORGANIZATION,
                "Alpha Trading Group", "alpha trading group", null, null);

        EntityIdentifierEntity idA = new EntityIdentifierEntity(
                UUID.randomUUID(), a.getId(), "TAX_ID", "EIN-99-1234", "ein-99-1234");
        EntityIdentifierEntity idB = new EntityIdentifierEntity(
                UUID.randomUUID(), b.getId(), "TAX_ID", "EIN-99-1234", "ein-99-1234");

        MatchScore score = matcher.score(a, List.of(idA), b, List.of(), List.of(idB));
        assertTrue(score.score() >= 0.95);
    }
}
