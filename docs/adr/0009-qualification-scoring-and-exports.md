# ADR-0009: Reproducible Qualification Scoring, Review Audit, and Safe Exports

- **Status:** Accepted
- **Date:** 2026-12-02
- **Phase:** Phase 8 — Qualification, Scoring & Results Workspace

## Context
Verified entities and claims must be turned into explainable, reproducible qualification results that operators can filter, sort, review, audit, and export without opaque scoring or spreadsheet formula-injection risks.

## Decision
1. **Versioned Weighted Scoring (`QualificationScoringService`):** Each outcome module defines explicit weighted criteria (`scoreVersion = "1.0.0"`) with optional custom weight overrides and hard filters. Missing criteria are recorded explicitly (`missingData = true`, `earnedScore = 0`, rationale). `CONTRADICTED` claims are excluded from positive scoring and surfaced in `uncertaintyNotes`; `STALE` claims receive reduced weight (`0.50`) and are flagged.
2. **Separation of Concerns:** Every `QualificationResultEntity` (`V8__phase8_qualification_results.sql`) stores `scoreBreakdown`, `observations`, `inferences`, `recommendations`, `uncertaintyNotes`, `exclusionReasons`, and linked `evidenceIds`.
3. **Audited Operator Review:** Manual review transitions (`PENDING`, `ACCEPTED`, `REJECTED`, `CONTACTED`) update `qualification_results` and append immutable records to `qualification_review_audit`.
4. **Safe Exports:** CSV export (`/api/results/export.csv`) uses RFC-4180 quoting and prefixes leading formula characters (`=`, `+`, `-`, `@`, `\t`, `\r`) with `'` to prevent spreadsheet formula injection. JSON export (`/api/results/export.json`) returns the full structured breakdown.

## Consequences
- Every score is reproducible for a given evidence set and `scoreVersion`, and every criterion factor links directly to supporting evidence IDs.
