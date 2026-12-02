# Syllect Operations & Production Deployment

## Architecture & Topology
Syllect runs as a single-node modular monolith backed by PostgreSQL:
- **Caddy (`caddy`)**: Terminates HTTPS/TLS (`deploy/Caddyfile`), sets security headers, and routes `/api/*` and `/actuator/health*` to the backend and all other paths to the frontend.
- **Frontend (`frontend`)**: Multi-stage Node 22 + Nginx (`frontend/Dockerfile`, `frontend/nginx.conf`) serving the React/Vite bundle.
- **Backend (`backend`)**: Multi-stage Maven + Eclipse Temurin 21 JRE (`backend/Dockerfile`) running with `SPRING_PROFILES_ACTIVE=prod` (`application-prod.yml`).
- **PostgreSQL (`postgres`)**: Persistent `postgres:16-alpine` volume (`postgres_prod_data`).

## Starting in Production
1. Copy `.env.example` to `.env` and set strong `POSTGRES_PASSWORD`, `SYLLECT_DOMAIN`, `CORS_ALLOWED_ORIGINS`, and optional API keys (`OPENAI_API_KEY`, `SERPER_API_KEY`).
2. Start the stack:
   ```bash
   docker compose -f docker-compose.prod.yml up -d --build
   ```
3. Verify health:
   - `GET /actuator/health` -> `{"status":"UP"}`
   - `GET /actuator/health/liveness` and `/actuator/health/readiness`
   - Authenticated `GET /actuator/metrics`

## Governance, Quotas & Kill Switches
Configured via `syllect.governance.*` in `application.yml` (and environment overrides):
- `AI_ENABLED` (`syllect.governance.ai-enabled`): Kill switch for all LLM calls (`StructuredAiClient`); returns HTTP `503 Service Unavailable` when `false`.
- `ACQUISITION_ENABLED` (`syllect.governance.acquisition-enabled`): Kill switch for discovery and HTTP acquisition (`DiscoveryService`, `HttpAcquisitionClient`); returns HTTP `503 Service Unavailable` when `false`.
- `syllect.governance.max-active-workflows-per-user` (default `5`): Caps concurrent `PENDING`/`RUNNING` workflows per user (HTTP `429`).
- `syllect.governance.max-ai-calls-per-user-per-hour` (default `120`) & `max-ai-cost-per-user-per-day-usd` (default `10.0`): Per-user AI usage & cost guardrails (HTTP `429`).
- `API_RATE_LIMIT_PER_MINUTE` (`syllect.governance.api-rate-limit-per-minute`, default `180`): Fixed-window per-IP rate limit on `/api/**` (excluding `/api/health`), returning HTTP `429` with `Retry-After: 60`.
- `syllect.governance.execution-log-retention-days` (default `30`): Daily scheduled purge (`RetentionCleanupService`) at 03:00 UTC.

## Observability & Graceful Shutdown
- **Correlation IDs**: `CorrelationIdFilter` propagates or generates `X-Correlation-ID` on every HTTP request/response and populates SLF4J MDC (`corr=...` in logs).
- **Graceful Shutdown**: `server.shutdown: graceful` with `spring.lifecycle.timeout-per-shutdown-phase: 30s` allows active requests and workflow tasks to drain before exit.
- **Database Pool**: HikariCP sized via `DB_POOL_MAX` (default `15`) and `DB_POOL_MIN` (default `2`).

## Backups & Recovery
- Create backup:
  ```bash
  ./scripts/backup-postgres.sh ./backups
  ```
- Restore backup:
  ```bash
  ./scripts/restore-postgres.sh ./backups/syllect-<timestamp>.sql.gz
  ```
