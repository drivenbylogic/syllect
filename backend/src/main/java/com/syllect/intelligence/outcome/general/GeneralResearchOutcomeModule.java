package com.syllect.intelligence.outcome.general;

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
public class GeneralResearchOutcomeModule implements OutcomeModule {

    private static final OutcomeModuleDescriptor DESCRIPTOR = new OutcomeModuleDescriptor(
            "general-research",
            "1.0.0",
            "General Research",
            "Reusable topic research gathering evidence-backed findings, contradictions, knowledge gaps, and synthesis.",
            List.of(
                    new OutcomeField("topic", "STRING", true, "Research topic or question"),
                    new OutcomeField("researchQuestions", "STRING", false, "Specific sub-questions"),
                    new OutcomeField("targetUrl", "STRING", false, "Optional seed URL to inspect")
            ),
            List.of("finding", "fact", "metric", "source_claim"),
            "general-research-v1",
            List.of(
                    new ScoringRule("evidence_coverage", 0.50, "Number of evidence-backed observations"),
                    new ScoringRule("verification_ratio", 0.50, "Share of claims verified without contradiction")
            ),
            8,
            300,
            "Synthesize findings with explicit provenance, contradictions, and knowledge gaps."
    );

    @Override
    public OutcomeModuleDescriptor descriptor() {
        return DESCRIPTOR;
    }

    @Override
    public void validateInputs(Map<String, Object> inputs) {
        OutcomeEvaluationSupport.requireNonBlankString(inputs, "topic", DESCRIPTOR.id());
    }

    @Override
    public WorkflowDefinitionSpec buildWorkflowTemplate(String objective, Map<String, Object> inputs) {
        validateInputs(inputs);
        String topic = OutcomeEvaluationSupport.optionalString(inputs, "topic");
        String targetUrl = OutcomeEvaluationSupport.optionalString(inputs, "targetUrl");
        String query = (topic + " " + objective).trim();

        return OutcomeEvaluationSupport.buildStandardWorkflow(
                "General Research: " + topic,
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

        long verified = claims.stream().filter(c -> c.getVerificationStatus() == VerificationStatus.VERIFIED).count();
        long contradicted = claims.stream().filter(c -> c.getVerificationStatus() == VerificationStatus.CONTRADICTED).count();
        long stale = claims.stream().filter(c -> c.getVerificationStatus() == VerificationStatus.STALE).count();

        double coverageScore = observations.isEmpty() ? 0.0 : Math.min(0.5, observations.size() * 0.15);
        double verificationScore = claims.isEmpty() ? 0.0 : (0.5 * verified / claims.size());
        double score = Math.max(0.0, Math.min(1.0, coverageScore + verificationScore));

        List<String> inferences = new ArrayList<>();
        if (contradicted > 0) {
            inferences.add(contradicted + " claim(s) show contradictions across sources and require operator review.");
        }
        if (stale > 0) {
            inferences.add(stale + " claim(s) are stale and should be refreshed from current sources.");
        }
        if (observations.isEmpty()) {
            inferences.add("No evidence-backed observations recorded yet.");
        }

        List<String> recommendations = new ArrayList<>();
        if (verified < claims.size() || observations.isEmpty()) {
            recommendations.add("Gather additional independent primary sources to corroborate unverified findings.");
        } else {
            recommendations.add("Findings are corroborated; ready for synthesis export.");
        }

        String label = OutcomeEvaluationSupport.qualificationLabel(score, observations.size());
        Map<String, Object> structured = new LinkedHashMap<>();
        structured.put("topic", OutcomeEvaluationSupport.optionalString(context.inputs(), "topic"));
        structured.put("entityName", context.entity().getCanonicalName());
        structured.put("observationCount", observations.size());
        structured.put("verifiedCount", verified);
        structured.put("contradictedCount", contradicted);
        structured.put("staleCount", stale);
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
