# ADR-0007: Provider-Independent AI Gateway, Prompt Versioning, and Bounded Planning

- **Status:** Accepted
- **Date:** 2026-12-02
- **Phase:** Phase 6 — AI Intelligence Layer

## Context
Syllect uses AI for objective interpretation, workflow DAG planning, query generation, structured extraction, evidence analysis, qualification assistance, and evaluation. AI outputs must be provider-independent, cost/latency-observable, resilient to malformed JSON and prompt injection, and incapable of bypassing security or invoking unregistered capabilities.

## Decision
1. **Provider-Independent Gateway:** All AI calls pass through `AiGateway` (`platform.ai`), with `SpringAiOpenAiGateway` as the first adapter using Spring AI (`spring-ai-openai`) and `OPENAI_API_KEY` from environment configuration.
2. **Model Profiles & Prompt Registry:** Task-specific `ModelProfile` presets route lightweight tasks to smaller/faster models (`gpt-4o-mini`) and reasoning/synthesis tasks to stronger models (`gpt-4o`). `PromptRegistry` versions every prompt (`1.0.0`) and wraps untrusted external source text in `<untrusted_source_data>` tags with explicit system-level isolation instructions.
3. **Structured Output & Deterministic Guardrails:** `StructuredAiClient` enforces JSON schema deserialization with a bounded correction-retry budget (`MAX_CORRECTION_RETRIES = 2`), deterministic fallbacks, and persistent `ai_usage_metrics` tracking (tokens, latency, estimated cost, status).
4. **Planner & Grounding Enforcement:** `AiPlannerService` validates every generated DAG through `DagValidator` before execution, rejecting unknown capabilities, cycles, or budget violations. `AiExtractionService` verifies that every extracted claim's quote (`excerpt`) is grounded in the source document before creating `SOURCE_BACKED` claims.

## Consequences
- AI cannot execute arbitrary code or unregistered capabilities.
- Every plan, prompt/model version, evaluation, and usage cost is recorded for reproducibility.
