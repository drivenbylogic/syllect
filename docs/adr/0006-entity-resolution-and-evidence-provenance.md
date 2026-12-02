# ADR-0006: Entity Resolution, Auditable Merges, and Evidence-Backed Claims

- **Status:** Accepted
- **Date:** 2026-12-02
- **Phase:** Phase 5 — Entity Intelligence & Evidence

## Context
Syllect must deduplicate discovered organizations safely, prevent false-positive merges, and ensure material facts are represented as claims linked to traceable evidence rather than unverified naked values.

## Decision
1. **Deterministic Entity Resolution:** `EntityNameNormalizer` normalizes organization names (stripping punctuation and common legal suffixes such as `Inc`, `LLC`, `Ltd`, `Pvt`, `Corp`, `GmbH`) and domains. `DeterministicEntityMatcher` scores candidates using domain, external identifiers, normalized names, aliases, and token similarity while penalizing conflicting domains or location hints to prevent false positives. Potential duplicates above `0.60` are queued in `entity_merge_candidates` for review.
2. **Auditable & Reversible Merges:** `EntityService.mergeEntities` transitions the source entity to `MERGED`, moves aliases, identifiers, and claims to the target entity, and records a pre-merge `snapshot_json` in `entity_merge_history` so `revertMerge` can restore the prior state cleanly.
3. **Mandatory Provenance & Independent Confirmation:** `ClaimService` requires at least one linked `EvidenceEntity` (`sourceId`/`documentId`, `sourceUrl`, `contentHash`, `locator`, `excerpt`, `extractionMethod`, `retrievedAt`) for `SOURCE_BACKED` claims; `USER_PROVIDED` and `INFERRED` claims are explicitly labeled. Verification deduplicates supporting evidence by `contentHash` / `sourceId` so repeated copies of one source do not count as independent confirmation, and flags `CONTRADICTED` or `STALE` claims distinctly.

## Consequences
- Every factual assertion is inspectable down to its source URL, locator, excerpt, and freshness.
- Phase 6 can plug in AI-assisted matching or extraction without altering the core provenance/merge model.
