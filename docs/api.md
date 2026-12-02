# Syllect REST API (Phase 1)

All endpoints are served under `/api`. Protected endpoints require an authenticated session cookie; unauthenticated requests return `401 Unauthorized`. State-changing authenticated requests (`POST`, `PUT`, `DELETE`) require the `X-XSRF-TOKEN` header matching the `XSRF-TOKEN` cookie.

## Error Format
Errors return JSON with:
```json
{
  "timestamp": "2026-12-02T04:30:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "fieldErrors": {
    "name": "must not be blank"
  }
}
```

## Health
- `GET /api/health` (public) — Returns `{ status, service, timestamp }`.

## Authentication (`/api/auth`)
- `GET /api/auth/csrf` (public) — Initializes and returns `{ token }` for CSRF.
- `POST /api/auth/register` (public) — Body: `{ email, displayName, password }`. Creates user, establishes session, returns `201 Created` with `UserResponse`. Returns `409 Conflict` if email already exists.
- `POST /api/auth/login` (public) — Body: `{ email, password }`. Authenticates, establishes session, returns `200 OK` with `UserResponse`.
- `POST /api/auth/logout` (authenticated) — Invalidates session, returns `204 No Content`.
- `GET /api/auth/me` (authenticated) — Returns current `UserResponse` (`{ id, email, displayName, createdAt }`).

## Projects (`/api/projects`)
All project endpoints are scoped to the authenticated user (`ownerId`). Accessing another user's project returns `404 Not Found`.

- `GET /api/projects?status={ACTIVE|ARCHIVED}&page=0&size=20` — Paginated list sorted by `updatedAt` DESC (`size` capped at 100). Returns `PageResponse<ProjectResponse>`.
- `POST /api/projects` — Body: `{ name, description?, objective }`. Returns `201 Created` with `ProjectResponse`.
- `GET /api/projects/{projectId}` — Returns `ProjectResponse`.
- `PUT /api/projects/{projectId}` — Body: `{ name, description?, objective, status? }`. Returns `ProjectResponse`.
- `DELETE /api/projects/{projectId}` — Deletes project and cascaded runs. Returns `204 No Content`.

## Outcome Profiles & Research Runs
- `GET /api/outcome-profiles` — Returns list of available Phase 1 outcome profiles (`commercial-prospecting`, `csr-intelligence`, `general-research`).
- `GET /api/projects/{projectId}/runs?page=0&size=20` — Paginated runs for an owned project, sorted by `createdAt` DESC.
- `POST /api/projects/{projectId}/runs` — Body: `{ objective?, outcomeProfile }`. Creates a `PLANNED` run record (if `objective` is blank/omitted, inherits the project's objective). Execution is deferred to Phase 2. Returns `201 Created` with `ResearchRunResponse`.
- `GET /api/runs?page=0&size=20` — Paginated runs across all projects owned by the authenticated user.
- `GET /api/runs/{runId}` — Returns `ResearchRunResponse` if owned.

## Capabilities & Workflows (Phase 2)
- `GET /api/capabilities` — Lists registered capability contracts (`id`, `version`, `description`, `inputSchema`, `outputSchema`, `defaultTimeoutSeconds`, `defaultMaxRetries`).
- `POST /api/workflows` — Validates DAG (`DagValidator`) and starts a persisted workflow run. Body: `{ name, version?, researchRunId?, budgetMaxTasks?, budgetMaxDurationSeconds?, nodes: [{ nodeKey, capabilityId, params, dependsOn, conditionType?, timeoutSeconds?, maxRetries? }] }`. Returns `201 Created` with `WorkflowRunDetailResponse`.
- `GET /api/workflows?page=0&size=20` — Paginated list of owned `WorkflowRunSummaryResponse`.
- `GET /api/workflows/{workflowRunId}` — Returns `WorkflowRunDetailResponse` with task statuses, attempt counts, outputs, and errors.
- `GET /api/workflows/{workflowRunId}/logs` — Returns chronological `WorkflowLogResponse` entries.
- `POST /api/workflows/{workflowRunId}/cancel` — Cancels the workflow run and any pending/running tasks. Returns `WorkflowRunDetailResponse`.

## Sources (Phase 3)
- `GET /api/sources?status={DISCOVERED|ACQUIRED|BLOCKED|FAILED|SKIPPED}&page=0&size=20` — Paginated list of owned discovered/acquired sources.
- `GET /api/sources/{sourceId}` — Returns `SourceResponse` if owned.
- `GET /api/workflows/{workflowRunId}/sources` — Lists sources associated with an owned workflow run.

## Documents (Phase 4)
- `GET /api/documents?status={PROCESSED|FAILED|UNSUPPORTED}&page=0&size=20` — Paginated list of owned processed documents.
- `GET /api/documents/{documentId}` — Returns `DocumentDetailResponse` including normalized text preview, metadata, links, extracted structured data, and ordered `sections` with `locator`s.
- `GET /api/sources/{sourceId}/documents` — Lists documents associated with an owned source.

## Entities, Claims & Evidence (Phase 5)
- `GET /api/entities?page=0&size=20` — Paginated list of active owned organization entities.
- `POST /api/entities` — Creates an organization entity (`canonicalName`, `primaryDomain?`, `locationHint?`, `aliases?`, `identifiers?`, `sourceId?`) and computes deterministic duplicate merge candidates.
- `GET /api/entities/{entityId}` — Returns `EntityDetailResponse` with aliases, identifiers, and relationships.
- `POST /api/entities/{entityId}/relationships` — Links two owned entities (`toEntityId`, `relationshipType`, `sourceId?`, `confidence?`).
- `GET /api/entities/candidates` — Lists `PENDING_REVIEW` duplicate merge candidates.
- `POST /api/entities/candidates/{candidateId}/reject` — Dismisses a merge candidate.
- `POST /api/entities/merge` — Merges `sourceEntityId` into `targetEntityId` with auditable snapshot history.
- `POST /api/entities/merges/{mergeId}/revert` — Reverts a previous merge from snapshot history.
- `GET /api/evidence` / `POST /api/evidence` — Lists or records evidence (`sourceId?`, `documentId?`, `sourceUrl?`, `locator?`, `excerpt`, `extractionMethod?`).
- `GET /api/entities/{entityId}/claims` / `POST /api/entities/{entityId}/claims` — Lists or creates claims (`SOURCE_BACKED` requires `evidenceIds`; `USER_PROVIDED` and `INFERRED` are explicitly labeled).
- `POST /api/claims/{claimId}/evidence` — Attaches supporting or contradicting evidence and re-verifies.
- `POST /api/entities/{entityId}/verify` — Re-evaluates verification status (`VERIFIED`, `UNVERIFIED`, `CONTRADICTED`, `STALE`).

## AI Intelligence (Phase 6)
- `POST /api/ai/plan` — Interprets objective, generates a bounded DAG using registered capabilities, validates via `DagValidator`, and optionally starts execution (`execute: true`).
- `GET /api/ai/plans` — Lists recent owned AI plans with rationale, prompt version, and model name.
- `GET /api/ai/usage` — Returns AI usage summary (calls, input/output tokens, estimated cost USD, latency, status).
- `GET /api/ai/evaluations` — Returns recent AI evaluation records (`PLAN_VALIDITY`, `GROUNDING`, etc.).
- `POST /api/ai/documents/{documentId}/extract` — Extracts grounded claims from a processed document into `EvidenceEntity` + `ClaimEntity`.
- `POST /api/ai/entities/{entityId}/analyze` — Produces evidence-grounded analysis and qualification assessment.

## Outcome Modules (Phase 7)
- `GET /api/outcome-modules` — Lists registered outcome modules (`commercial-prospecting`, `csr-intelligence`, `general-research`) with input/extraction schemas and scoring rules.
- `POST /api/outcome-modules/{moduleId}/run` — Validates module inputs and starts a core-capability workflow run.
- `POST /api/outcome-modules/{moduleId}/evaluate/{entityId}` — Evaluates an entity's claims/evidence against the module and persists an `OutcomeResultResponse` separating observations, inferences, and recommendations.
- `GET /api/outcome-results?page=0&size=20` — Paginated list of owned outcome evaluation results.

## Qualification & Results Workspace (Phase 8)
- `POST /api/results/qualify` — Scores and qualifies an owned entity (`entityId`, `outcomeModuleId`, `customWeights?`, `strictHardFilters?`).
- `GET /api/results?outcomeModuleId=&qualificationStatus=&reviewStatus=&search=&minScore=&sortBy=score&page=0&size=20` — Filtered, sorted, paginated qualification results.
- `GET /api/results/{resultId}` — Returns `QualificationResultDetailResponse` with `scoreBreakdown`, `observations`, `inferences`, `recommendations`, `uncertaintyNotes`, `evidenceIds`, and `auditTrail`.
- `POST /api/results/{resultId}/review` — Updates `reviewStatus` (`PENDING`, `ACCEPTED`, `REJECTED`, `CONTACTED`) and `notes`, appending an audit record.
- `GET /api/results/run-summary/{workflowRunId}` — Aggregates workflow status, sources, entities, qualified/excluded counts, uncertainty, and AI cost.
- `GET /api/results/export.csv` & `GET /api/results/export.json` — Downloads filtered results in CSV (formula-injection sanitized) or structured JSON.
