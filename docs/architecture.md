# Architecture & Package Conventions

## Overview
Syllect is built as a **modular monolith** using a single Spring Boot application (`backend/`) and a single PostgreSQL database, paired with a React + TypeScript + Vite SPA (`frontend/`).

## Backend Package Structure
Root package: `com.syllect.intelligence`

| Package | Responsibility |
| :--- | :--- |
| `api` | REST controllers, request/response DTOs, validation, exception handling, security config |
| `application` | Use-case orchestration (projects, research runs, review workflows) |
| `platform.workflow` | Persisted DAG workflow definitions, validation, execution engine, task state machine |
| `platform.capability` | Capability contracts and registry |
| `platform.ai` | Provider-independent AI gateway, model profiles, prompt registry, structured output, evaluation |
| `platform.entity` | Entity registry, aliases, relationships, deterministic/assisted resolution |
| `platform.evidence` | Claims, evidence, provenance, verification, freshness |
| `platform.source` | Sources, documents, snapshots, metadata |
| `platform.analysis` | Reusable analysis and scoring primitives |
| `acquisition.search` | Search provider adapters |
| `acquisition.http` | Policy-controlled HTTP acquisition and URL/SSRF guardrails |
| `acquisition.browser` | Playwright fallback acquisition |
| `acquisition.document` | Document acquisition and extraction |
| `outcome` | Pluggable outcome modules (`commercial-prospecting`, `csr-intelligence`, `general-research`) |
| `infrastructure` | Persistence, durable queue/worker support, storage abstraction, observability |

> Packages are introduced incrementally per phase. Do not create empty speculative classes ahead of their phase.

## Code Style & Quality Conventions
- **Java:** Target Java 21 LTS (`--release 21`), 4-space indentation, max line length 120 (`.editorconfig`).
- **DTOs vs Entities:** Never expose JPA persistence entities directly from REST controllers.
- **Migrations:** Forward-only Flyway migrations (`src/main/resources/db/migration`).
- **TypeScript / React:** Strict TypeScript (`strict: true`), 2-space indentation, ESLint clean before commit.
- **Secrets:** Never commit `.env` or credentials. Use `.env.example` for safe placeholder documentation.
