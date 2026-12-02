# ADR-0001: Initial Architecture and Technology Stack

- **Status:** Accepted
- **Date:** 2026-12-01
- **Phase:** Phase 0 — Project Foundation

## Context
Syllect is an evidence-oriented web intelligence and prospecting engine built incrementally by a solo developer. It requires durable workflow execution, structured data & provenance storage, controlled web acquisition, and an interactive research UI.

## Decision
1. **Modular Monolith:** Single Spring Boot 3.x backend (`com.syllect.intelligence`) with explicit package boundaries and a single PostgreSQL database.
2. **Language & Build:** Java 21 LTS bytecode target via Maven on the backend; React + TypeScript + Vite + Tailwind CSS on the frontend.
3. **Deferred Infrastructure:** Do not introduce Redis, RabbitMQ, Kafka, Temporal, Kubernetes, microservices, or vector databases (e.g., pgvector) until a measured need justifies a separate ADR.
4. **Local Development:** Docker Compose manages PostgreSQL locally; environment variables are documented in `.env.example`.

## Consequences
- Low operational overhead for solo development and fast local iteration.
- Clear package boundaries allow enforcing dependency rules (e.g., via ArchUnit in later phases) and future extraction if ever needed.
