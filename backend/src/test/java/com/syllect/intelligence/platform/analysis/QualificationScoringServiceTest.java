package com.syllect.intelligence.platform.analysis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.syllect.intelligence.infrastructure.persistence.ClaimEntity;
import com.syllect.intelligence.infrastructure.persistence.EntityRecord;
import com.syllect.intelligence.infrastructure.persistence.EvidenceEntity;
import com.syllect.intelligence.platform.analysis.QualificationScoringService.ScoringOutcome;
import com.syllect.intelligence.platform.entity.EntityType;
import com.syllect.intelligence.platform.evidence.ClaimService.EvidenceLinkView;
import com.syllect.intelligence.platform.evidence.EvidenceStance;
import com.syllect.intelligence.platform.evidence.ExtractionMethod;
import com.syllect.intelligence.platform.evidence.ProvenanceType;
import com.syllect.intelligence.platform.evidence.VerificationStatus;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class QualificationScoringServiceTest {

    private final QualificationScoringService scoringService = new QualificationScoringService();

    @Test
    void scoringIsReproducibleHandlesMissingDataAndStrictHardFilters() {
        UUID ownerId = UUID.randomUUID();
        EntityRecord entity = new EntityRecord(
                UUID.randomUUID(), ownerId, EntityType.ORGANIZATION,
                "Acme Freight", "acme freight", "acme.example", "Chicago");

        EvidenceEntity ev = new EvidenceEntity(
                UUID.randomUUID(), ownerId, null, null, "https://acme.example", "h1", "section:0",
                "Acme Freight builds web portals", ExtractionMethod.DETERMINISTIC, Instant.now());

        ClaimEntity signal = new ClaimEntity(
                UUID.randomUUID(), ownerId, entity.getId(), "digital_signal", "Web portal", "web portal",
                ProvenanceType.SOURCE_BACKED, VerificationStatus.VERIFIED, 0.90, Instant.now(), null);

        Map<UUID, List<EvidenceLinkView>> evMap = Map.of(
                signal.getId(), List.of(new EvidenceLinkView(EvidenceStance.SUPPORTING, ev)));

        ScoringOutcome first = scoringService.score(
                entity, "commercial-prospecting", List.of(signal), evMap, null, false);
        ScoringOutcome second = scoringService.score(
                entity, "commercial-prospecting", List.of(signal), evMap, null, false);

        assertEquals(first.totalScore(), second.totalScore());
        assertEquals(first.scoreVersion(), second.scoreVersion());
        assertEquals(0.35, first.totalScore());
        assertTrue(first.scoreBreakdown().stream().anyMatch(f -> f.missingData()));

        // With strictHardFilters=true, missing industry_geography_match causes EXCLUDED
        ScoringOutcome strict = scoringService.score(
                entity, "commercial-prospecting", List.of(signal), evMap, null, true);
        assertEquals(QualificationStatus.EXCLUDED, strict.qualificationStatus());
        assertFalse(strict.exclusionReasons().isEmpty());
    }

    @Test
    void csvExportSanitizesFormulaInjection() {
        assertEquals("\"'=CMD|'/C calc'!A0\"", QualificationResultService.csvCell("=CMD|'/C calc'!A0"));
        assertEquals("\"'+1+1\"", QualificationResultService.csvCell("+1+1"));
        assertEquals("\"'@SUM(A1)\"", QualificationResultService.csvCell("@SUM(A1)"));
        assertEquals("\"Acme \"\"Corp\"\"\"", QualificationResultService.csvCell("Acme \"Corp\""));
    }
}
