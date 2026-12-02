package com.syllect.intelligence.outcome.csr;

import com.syllect.intelligence.infrastructure.persistence.ClaimEntity;
import com.syllect.intelligence.outcome.OutcomeContext;
import com.syllect.intelligence.outcome.OutcomeEvaluationResult;
import com.syllect.intelligence.outcome.OutcomeEvaluationResult.ObservationItem;
import com.syllect.intelligence.outcome.OutcomeEvaluationSupport;
import com.syllect.intelligence.outcome.OutcomeField;
import com.syllect.intelligence.outcome.OutcomeModule;
import com.syllect.intelligence.outcome.OutcomeModuleDescriptor;
import com.syllect.intelligence.outcome.ScoringRule;
import com.syllect.intelligence.platform.workflow.WorkflowDefinitionSpec;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class CsrIntelligenceOutcomeModule implements OutcomeModule {

    private static final OutcomeModuleDescriptor DESCRIPTOR = new OutcomeModuleDescriptor(
            "csr-intelligence",
            "1.0.0",
            "CSR Intelligence",
            "Discover corporate CSR programs, focus themes, eligibility, and official CSR partnership channels for NGO alignment.",
            List.of(
                    new OutcomeField("focusTheme", "STRING", true, "CSR theme (e.g., education, healthcare, climate)"),
                    new OutcomeField("geography", "STRING", false, "Target geography"),
                    new OutcomeField("ngoProfile", "STRING", false, "NGO/trust profile for alignment assessment"),
                    new OutcomeField("targetUrl", "STRING", false, "Optional direct CSR page or report URL")
            ),
            List.of("csr_program", "focus_theme", "eligibility", "reported_spend", "report_year", "csr_contact"),
            "csr-intelligence-v1",
            List.of(
                    new ScoringRule("csr_program_and_theme", 0.40, "Evidence of CSR program and matching focus theme"),
                    new ScoringRule("eligibility_and_geography", 0.30, "Explicitly documented eligibility or geographic scope"),
                    new ScoringRule("official_csr_channel", 0.30, "Official CSR/foundation contact or partnership route")
            ),
            8,
            300,
            "Extract CSR program, spend, and eligibility strictly when evidence exists; never invent open funding cycles."
    );

    @Override
    public OutcomeModuleDescriptor descriptor() {
        return DESCRIPTOR;
    }

    @Override
    public void validateInputs(Map<String, Object> inputs) {
        OutcomeEvaluationSupport.requireNonBlankString(inputs, "focusTheme", DESCRIPTOR.id());
    }

    @Override
    public WorkflowDefinitionSpec buildWorkflowTemplate(String objective, Map<String, Object> inputs) {
        validateInputs(inputs);
        String theme = OutcomeEvaluationSupport.optionalString(inputs, "focusTheme");
        String geo = OutcomeEvaluationSupport.optionalString(inputs, "geography");
        String targetUrl = OutcomeEvaluationSupport.optionalString(inputs, "targetUrl");
        String query = ("CSR program " + theme + " " + geo + " " + objective).trim();

        return OutcomeEvaluationSupport.buildStandardWorkflow(
                "CSR Intelligence: " + theme,
                query,
                targetUrl,
                DESCRIPTOR.defaultMaxTasks(),
                DESCRIPTOR.defaultMaxDurationSeconds()
        );
    }

    @Override
    public OutcomeEvaluationResult evaluate(OutcomeContext context) {
        List<ClaimEntity> claims = context.claims();
        Set<UUID> evidenceIds = new LinkedHashSet<>();
        List<ObservationItem> observations = OutcomeEvaluationSupport.buildObservations(
                claims, context.evidenceByClaimId(), evidenceIds);

        List<ClaimEntity> programClaims = OutcomeEvaluationSupport.findByPredicates(
                claims, Set.of("csr_program", "focus_theme"));
        List<ClaimEntity> eligibilityClaims = OutcomeEvaluationSupport.findByPredicates(
                claims, Set.of("eligibility", "geography"));
        List<ClaimEntity> spendClaims = OutcomeEvaluationSupport.findByPredicates(
                claims, Set.of("reported_spend", "report_year"));
        List<ClaimEntity> contactClaims = OutcomeEvaluationSupport.findByPredicates(
                claims, Set.of("csr_contact", "partnership_route", "csr_email"));

        double score = 0.0;
        if (!programClaims.isEmpty()) score += 0.40;
        if (!eligibilityClaims.isEmpty()) score += 0.30;
        if (!contactClaims.isEmpty()) score += 0.30;

        List<String> inferences = new ArrayList<>();
        String ngoProfile = OutcomeEvaluationSupport.optionalString(context.inputs(), "ngoProfile");
        if (eligibilityClaims.isEmpty()) {
            inferences.add("No explicit CSR eligibility criteria observed in evidence; do not assume funding eligibility or an open cycle.");
        } else if (!ngoProfile.isBlank()) {
            inferences.add("CSR program themes/eligibility can be compared against NGO profile: " + ngoProfile);
        }

        List<String> recommendations = new ArrayList<>();
        if (!contactClaims.isEmpty()) {
            recommendations.add("Review official CSR channel (" + contactClaims.getFirst().getClaimValue() + ") and verify active submission windows.");
        } else {
            recommendations.add("Locate the organization's official CSR policy/annual report before initiating NGO outreach.");
        }

        String label = OutcomeEvaluationSupport.qualificationLabel(score, observations.size());
        Map<String, Object> structured = new LinkedHashMap<>();
        structured.put("entityName", context.entity().getCanonicalName());
        structured.put("programsAndThemes", programClaims.stream().map(ClaimEntity::getClaimValue).toList());
        structured.put("eligibility", eligibilityClaims.stream().map(ClaimEntity::getClaimValue).toList());
        structured.put("reportedSpendAndYear", spendClaims.stream().map(ClaimEntity::getClaimValue).toList());
        structured.put("csrContactRoutes", contactClaims.stream().map(ClaimEntity::getClaimValue).toList());
        structured.put("qualificationLabel", label);
        structured.put("score", score);

        return new OutcomeEvaluationResult(
                DESCRIPTOR.id(),
                DESCRIPTOR.version(),
                DESCRIPTOR.outputSchemaVersion(),
                score,
                label,
                observations,
                inferences,
                recommendations,
                OutcomeEvaluationSupport.dedupeIds(evidenceIds),
                structured
        );
    }
}
