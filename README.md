# Syllect

An evidence-oriented web intelligence, lead qualification, and research workspace engine with bounded AI assistance.

## Current Capabilities
- **Authentication & Workspace Isolation:** Session-based auth (`BCrypt`, HTTP-only cookies, CSRF protection) with strict per-user ownership on all resources.
- **Research Runs & DAG Workflow Engine:** Multi-step capability workflows with cycle/DAG validation, parallel task execution, lease-based claiming, retries, cancellation, and crash recovery.
- **Discovery & SSRF-Safe Acquisition:** Search discovery (`SerperSearchProvider`), URL policy validation (scheme, DNS, private/loopback IP blocking, redirect re-validation), per-domain throttling, and local artifact storage.
- **Document Processing & Evidence Extraction:** HTML/text normalization, chunking, deterministic entity matching, and evidence-linked claims.
- **Bounded AI & Outcome Modules:** Structured JSON AI extraction (`StructuredAiClient`) with deterministic fallback when `OPENAI_API_KEY` is unset, plus lead qualification, company/entity dossiers, change monitors, and saved items.
- **Hardening & Operations:** Correlation IDs (`X-Correlation-ID`), fixed-window API rate limiting (`429`), per-user AI/workflow quotas, operator kill switches (`AI_ENABLED`, `ACQUISITION_ENABLED`), scheduled log retention cleanup, Actuator health/readiness probes, and Caddy TLS production deployment.

## Prerequisites
- **Java:** JDK 21+ (Maven targets Java 21 bytecode)
- **Maven:** 3.9+
- **Node.js:** 20+ (with npm)
- **Docker & Docker Compose:** For PostgreSQL (local dev) or full production stack

## Environment Variables & Credentials

Copy `.env.example` to `.env` at the repository root before running locally or in production (never commit `.env`):

| Variable | Required? | Default | Purpose |
| --- | --- | --- | --- |
| `POSTGRES_DB` | No | `syllect` | PostgreSQL database name |
| `POSTGRES_USER` | No | `syllect` | PostgreSQL username |
| `POSTGRES_PASSWORD` | Yes (prod) | `syllect_local_dev_only` | PostgreSQL password |
| `POSTGRES_HOST` | No | `localhost` | PostgreSQL host |
| `POSTGRES_PORT` | No | `5432` | PostgreSQL port |
| `DB_POOL_MAX` / `DB_POOL_MIN` | No | `15` / `2` | HikariCP connection pool bounds |
| `SPRING_PROFILES_ACTIVE` | No | `local` (dev) / `prod` (Docker) | Active Spring profile (`local`, `prod`, `test`) |
| `SERVER_PORT` | No | `8085` | Backend HTTP port |
| `CORS_ALLOWED_ORIGINS` | No | `http://localhost:5175` | Comma-separated allowed CORS origins |
| `FRONTEND_PORT` | No | `5175` | Vite dev server port |
| `VITE_API_BASE_URL` | No | `http://localhost:8085` | Vite dev proxy target for `/api` |
| `SERPER_API_KEY` | Optional | *(empty)* | Google Serper API key for live web search discovery |
| `OPENAI_API_KEY` | Optional | *(empty)* | OpenAI API key for LLM calls (uses deterministic fallback if unset) |
| `AI_ENABLED` | No | `true` | Operator kill switch for AI calls (`syllect.governance.ai-enabled`) |
| `ACQUISITION_ENABLED` | No | `true` | Operator kill switch for search & HTTP fetch (`syllect.governance.acquisition-enabled`) |
| `API_RATE_LIMIT_PER_MINUTE` | No | `180` | Per-principal/IP fixed-window rate limit on `/api/**` |
| `SYLLECT_DOMAIN` | Prod only | `localhost` | Public domain for Caddy automatic HTTPS (`deploy/Caddyfile`) |

> **Note:** No external API credentials (`SERPER_API_KEY`, `OPENAI_API_KEY`) are required to boot, register/sign in, run workflows, or test the UI—Syllect automatically uses deterministic fallbacks when `OPENAI_API_KEY` is omitted. Add `SERPER_API_KEY` and `OPENAI_API_KEY` to `.env` when you want live web search and LLM-backed extraction/synthesis.

## Terminal Commands: Running Locally

### 1. Create `.env`
**PowerShell:**
```powershell
Copy-Item .env.example .env
```
**Bash:**
```bash
cp .env.example .env
```

### 2. Start PostgreSQL
```bash
docker compose up -d postgres
docker compose ps
```

### 3. Start the Backend (Terminal 1)
```bash
cd backend
mvn spring-boot:run "-Dspring-boot.run.profiles=local"
```
Verify backend health:
- `http://localhost:8085/api/health`
- `http://localhost:8085/actuator/health`

### 4. Start the Frontend (Terminal 2)
```bash
cd frontend
npm install
npm run dev
```
Open `http://localhost:5175`, register an account, and sign in.

## Terminal Commands: Production Stack (Docker Compose + Caddy)
```bash
cp .env.example .env
# Edit .env with strong POSTGRES_PASSWORD, SYLLECT_DOMAIN, and CORS_ALLOWED_ORIGINS
docker compose -f docker-compose.prod.yml up -d --build
```
Database backup and restore:
```bash
./scripts/backup-postgres.sh ./backups
./scripts/restore-postgres.sh ./backups/syllect-<timestamp>.sql.gz
```

## Build & Verification Commands
- **Backend tests:** `cd backend && mvn test`
- **Backend full verify:** `cd backend && mvn -B verify`
- **Frontend lint & build:** `cd frontend && npm run lint && npm run build`

## Documentation
- [User Guide (How to Use Each Module)](docs/user-guide.md)
- [Architecture & Package Conventions](docs/architecture.md)
- [ADR-0001: Initial Architecture and Stack](docs/adr/0001-initial-architecture-and-stack.md)
- [Operations & Production Deployment](docs/operations.md)
- [Security Review](docs/security-review.md)
