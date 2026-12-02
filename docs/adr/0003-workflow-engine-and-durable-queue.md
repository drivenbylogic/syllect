# ADR-0003: Durable Workflow Engine and PostgreSQL Queue

- **Status:** Accepted
- **Date:** 2026-12-02
- **Phase:** Phase 2 — Workflow & Task Execution Engine

## Context
Syllect requires a deterministic, durable DAG execution engine that schedules registered capabilities in dependency order, runs independent branches concurrently within bounded worker pools, supports retries/timeouts/cancellation, and recovers cleanly from process restarts without introducing external brokers (Redis, RabbitMQ, Temporal).

## Decision
1. **Persisted DAG & State Machine:** Store `workflow_definitions`, `workflow_runs`, `task_runs`, `task_attempts`, and `workflow_execution_logs` in PostgreSQL (`V2__phase2_workflow_engine.sql`). Enforce all task state transitions centrally in `TaskStateMachine`.
2. **Pre-execution Validation:** `DagValidator` validates every workflow before persistence: non-empty nodes, unique node keys, registered capability IDs, parameter schema/type validation via `CapabilityRegistry`, valid dependency references, no self-dependencies, bounded timeouts/retries, and acyclicity via Kahn's topological sort.
3. **Durable Queue & Concurrent Claiming:** `TaskClaimRepository` claims `READY` or due `RETRYING` tasks using `SELECT ... FOR UPDATE SKIP LOCKED` inside a transaction, assigning a `lease_owner` and `lease_expires_at`.
4. **Crash & Stale Lease Recovery:** `WorkflowRecoveryService` runs on `ApplicationReadyEvent` and on a configurable interval (`syllect.workflow.recovery-interval-ms`). Any `RUNNING` task whose `lease_expires_at` has passed is transitioned to `RETRYING` (if attempts remain) or `FAILED` (if retries exhausted), and any `PENDING` tasks with terminal dependencies are re-evaluated.
5. **Capability Boundary:** Workers execute only registered `CapabilityHandler` beans; plans cannot store or execute arbitrary code.

## Consequences
- Single-database operational simplicity with strong transactional guarantees.
- Multiple worker threads (or future worker instances) cannot claim the same task concurrently.
- All execution state, attempts, outputs, and logs are inspectable via REST and UI.
