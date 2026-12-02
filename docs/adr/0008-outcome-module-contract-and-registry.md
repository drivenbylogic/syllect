# ADR-0008: Outcome Module Contract and Registry

- **Status:** Accepted
- **Date:** 2026-12-02
- **Phase:** Phase 7 — Outcome Modules

## Context
Syllect supports multiple intelligence outcomes (Commercial Prospecting, CSR Intelligence, General Research). Outcome-specific logic must remain cleanly separated from core workflow execution, acquisition, document processing, and entity/evidence infrastructure.

## Decision
1. **Explicit Module Contract (`OutcomeModule`):** Every outcome module declares an `OutcomeModuleDescriptor` (stable ID/version, input schema, extraction schema fields, output schema version, scoring rules, budgets, and prompt focus) and implements `validateInputs`, `buildWorkflowTemplate`, and `evaluate`.
2. **Core-Only Composition:** Modules build `WorkflowDefinitionSpec` templates using only registered core capabilities (`acquisition.search`, `acquisition.fetch`, `processing.document`, `processing.extract`, `entity.resolve`, `core.merge`) and never implement custom crawlers or queues.
3. **Evidence-Linked Outputs:** `OutcomeEvaluationResult` separates evidence-backed `observations`, `inferences`, and `recommendations`, persisting results in `outcome_results` (`V7__phase7_outcome_modules.sql`).
   - `commercial-prospecting`: avoids asserting deficiencies from absence alone and prioritizes official business contact routes.
   - `csr-intelligence`: reports spend and eligibility strictly when evidence exists and never invents open funding cycles.
   - `general-research`: surfaces contradictions, stale claims, and knowledge gaps.

## Consequences
- New outcome modules can be added as Spring `@Component` beans implementing `OutcomeModule` without modifying core engine code.
