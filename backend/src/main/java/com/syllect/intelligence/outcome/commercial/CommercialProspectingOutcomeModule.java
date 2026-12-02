package com.syllect.intelligence.outcome.commercial;

import com.syllect.intelligence.infrastructure.persistence.ClaimEntity;
import com.syllect.intelligence.outcome.OutcomeContext;
import com.syllect.intelligence.outcome.OutcomeEvaluationResult;
import com.syllect.intelligence.outcome.OutcomeEvaluationResult.ObservationItem;
import com.syllect.intelligence.outcome.OutcomeEvaluationSupport;
import com.syllect.intelligence.outcome.OutcomeField;
import com.syllect.intelligence.outcome.OutcomeModule;
import com.syllect.intelligence.outcome.OutcomeModuleDescriptor;
import com.syllect.intelligence.outcome.ScoringRule;
import com.syllect.intelligence.platform.evidence.VerificationStatus;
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
public class CommercialProspectingOutcomeModule implements OutcomeModule {

    private static final OutcomeModuleDescriptor DESCRIPTOR = new OutcomeModuleDescriptor(
            "commercial-prospecting",
            "1.0.0",
            "Commercial Prospecting",
            "Identify organizations that may need web, software, or automation services and collect official business contact routes.",
            List.of(
                    new OutcomeField("industry", "STRING", true, "Target industry or vertical"),
                    new OutcomeField("geography", "STRING", false, "Target city, region, or country"),
                    new OutcomeField("targetServices", "STRING", false, "Services offered (e.g., web, automation)"),
                    new OutcomeField("targetUrl", "STRING", false, "Optional direct organization URL to inspect")
            ),
            List.of("industry", "geography", "digital_signal", "offering", "contact_route", "business_email"),
            "commercial-prospecting-v1",
            List.of(
                    new ScoringRule("industry_geography_match", 0.35, "Evidence of target industry/geography"),
                    new ScoringRule("digital_signal", 0.35, "Observed website/digital capability signals"),
                    new ScoringRule("business_contact_route", 0.30, "Official role-based business contact route")
            ),
            8,
            300,
            "Focus on official public website signals and business-level contact routes; never infer deficiencies from absence alone."
    );

    @Override
    public OutcomeModuleDescriptor descriptor() {
        return DESCRIPTOR;
    }

    @Override
    public void validateInputs(Map<String, Object> inputs) {
        OutcomeEvaluationSupport.requireNonBlankString(inputs, "industry", DESCRIPTOR.id());
    }

    @Override
    public WorkflowDefinitionSpec buildWorkflowTemplate(String objective, Map<String, Object> inputs) {
        validateInputs(inputs);
        String industry = OutcomeEvaluationSupport.optionalString(inputs, "industry");
        String geography = OutcomeEvaluationSupport.optionalString(inputs, "geography");
        String targetUrl = OutcomeEvaluationSupport.optionalString(inputs, "targetUrl");
        String query = (industry + " " + geography + " " + objective).trim();

        return OutcomeEvaluationSupport.buildStandardWorkflow(
                "Commercial Prospecting: " + industry,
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

        boolean hasIndustryOrGeo = OutcomeEvaluationSupport.hasVerifiedOrSupportedClaim(
                claims, Set.of("industry", "geography", "location"));
        List<ClaimEntity> signalClaims = OutcomeEvaluationSupport.findByPredicates(
                claims, Set.of("digital_signal", "website_signal", "offering", "service_need"));
        List<ClaimEntity> contactClaims = OutcomeEvaluationSupport.findByPredicates(
                claims, Set.of("contact_route", "business_email", "sales_email", "phone"));

        double score = 0.0;
        if (hasIndustryOrGeo) score += 0.35;
        if (!signalClaims.isEmpty()) score += 0.35;
        if (!contactClaims.isEmpty()) score += 0.30;

        long verifiedCount = claims.stream()
                .filter(c -> c.getVerificationStatus() == VerificationStatus.VERIFIED)
                .count();
        if (verifiedCount > 0) {
            score = Math.min(1.0, score + 0.05);
        }

        List<String> inferences = new ArrayList<>();
        if (signalClaims.isEmpty()) {
            inferences.add("No digital capability or service-need signal observed yet; avoid assuming deficiencies without inspecting official pages.");
        } else {
            inferences.add("Observed " + signalClaims.size() + " digital/offering signal(s) indicating potential service fit.");
        }

        List<String> recommendations = new ArrayList<>();
        if (!contactClaims.isEmpty()) {
            recommendations.add("Use the verified official business contact route (" + contactClaims.getFirst().getClaimValue() + ") for outreach.");
        } else {
            recommendations.add("Acquire the organization's official contact or partnerships page before outreach.");
        }

        String label = OutcomeEvaluationSupport.qualificationLabel(score, observations.size());
        Map<String, Object> structured = new LinkedHashMap<>();
        structured.put("entityName", context.entity().getCanonicalName());
        structured.put("primaryDomain", context.entity().getPrimaryDomain());
        structured.put("observedSignals", signalClaims.stream().map(ClaimEntity::getClaimValue).toList());
        structured.put("contactRoutes", contactClaims.stream().map(ClaimEntity::getClaimValue).toList());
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
