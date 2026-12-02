package com.syllect.intelligence.outcome;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.syllect.intelligence.application.BadRequestException;
import com.syllect.intelligence.infrastructure.persistence.EntityRecord;
import com.syllect.intelligence.outcome.commercial.CommercialProspectingOutcomeModule;
import com.syllect.intelligence.outcome.csr.CsrIntelligenceOutcomeModule;
import com.syllect.intelligence.outcome.general.GeneralResearchOutcomeModule;
import com.syllect.intelligence.platform.entity.EntityType;
import com.syllect.intelligence.platform.workflow.WorkflowDefinitionSpec;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OutcomeModuleBoundaryTest {

    private final CommercialProspectingOutcomeModule commercial = new CommercialProspectingOutcomeModule();
    private final CsrIntelligenceOutcomeModule csr = new CsrIntelligenceOutcomeModule();
    private final GeneralResearchOutcomeModule general = new GeneralResearchOutcomeModule();

    @Test
    void modulesValidateRequiredInputsAndBuildCoreCapabilityTemplates() {
        assertThrows(BadRequestException.class, () -> commercial.validateInputs(Map.of()));
        assertThrows(BadRequestException.class, () -> csr.validateInputs(Map.of()));
        assertThrows(BadRequestException.class, () -> general.validateInputs(Map.of()));

        WorkflowDefinitionSpec commercialWf = commercial.buildWorkflowTemplate(
                "Find logistics firms", Map.of("industry", "Logistics", "geography", "Chicago"));
        assertTrue(commercialWf.nodes().stream().anyMatch(n -> "acquisition.search".equals(n.capabilityId())));

        WorkflowDefinitionSpec csrWf = csr.buildWorkflowTemplate(
                "Inspect CSR", Map.of("focusTheme", "Education", "targetUrl", "https://example.org/csr"));
        assertTrue(csrWf.nodes().stream().anyMatch(n -> "processing.document".equals(n.capabilityId())));
    }

    @Test
    void commercialModuleNeverAssertsDeficienciesFromAbsenceAlone() {
        EntityRecord entity = new EntityRecord(
                UUID.randomUUID(), UUID.randomUUID(), EntityType.ORGANIZATION,
                "Acme Corp", "acme", "acme.example", "Chicago");
        OutcomeEvaluationResult result = commercial.evaluate(new OutcomeContext(
                entity.getOwnerId(), null, null, entity, Map.of("industry", "Logistics"), List.of(), Map.of()));
        assertEquals("INSUFFICIENT_DATA", result.qualificationLabel());
        assertTrue(result.observations().isEmpty());
        assertFalse(result.inferences().isEmpty());
        assertTrue(result.inferences().getFirst().contains("avoid assuming deficiencies"));
    }

    @Test
    void csrModuleNeverInventsEligibilityWithoutEvidence() {
        EntityRecord entity = new EntityRecord(
                UUID.randomUUID(), UUID.randomUUID(), EntityType.ORGANIZATION,
                "Global Bank", "global bank", "bank.example", "London");
        OutcomeEvaluationResult result = csr.evaluate(new OutcomeContext(
                entity.getOwnerId(), null, null, entity,
                Map.of("focusTheme", "Education", "ngoProfile", "Rural Literacy NGO"),
                List.of(), Map.of()));
        assertTrue(result.inferences().stream().anyMatch(s -> s.contains("do not assume funding eligibility")));
    }
}
