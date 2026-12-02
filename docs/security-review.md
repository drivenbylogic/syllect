# Syllect Security Review

## Authentication, Sessions & CSRF
- Session-based authentication using Spring Security (`HttpSessionSecurityContextRepository`) with BCrypt password hashing.
- Production profile (`application-prod.yml`) enforces `server.servlet.session.cookie.secure: true` and `server.forward-headers-strategy: framework` behind Caddy TLS termination.
- Cookie-based CSRF protection (`CookieCsrfTokenRepository.withHttpOnlyFalse()`) enabled for all mutating endpoints except `/api/auth/login` and `/api/auth/register`.
- CORS origins are explicitly configured via `CORS_ALLOWED_ORIGINS` (`SecurityConfig` / `application.yml`).

## Ownership & Authorization
- All user-owned resources (research runs, workflows, sources, documents, entities, dossiers, monitors, and saved items) are scoped to `ownerId` at the service/repository layer; unauthorized access returns `404` or `403`/`401` via `ApiExceptionHandler`.

## HTTP Headers & Transport Security
- `SecurityConfig` and `deploy/Caddyfile` / `frontend/nginx.conf` enforce:
  - `X-Frame-Options: DENY`
  - `X-Content-Type-Options: nosniff`
  - `Referrer-Policy: strict-origin-when-cross-origin`
  - `Strict-Transport-Security: max-age=31536000; includeSubDomains` (at Caddy TLS edge)

## Secrets Management
- Secrets (`POSTGRES_PASSWORD`, `OPENAI_API_KEY`, `SERPER_API_KEY`) are injected exclusively via environment variables; `.env` is gitignored and `.env.example` contains placeholder values only.

## Web Acquisition & SSRF Protection
- `UrlPolicyValidator` validates scheme (`http`/`https` only), resolves DNS, and blocks loopback, link-local, site-local, private, and multicast IP ranges before every request.
- `HttpAcquisitionClient` disables automatic redirects (`Redirect.NEVER`) and revalidates every redirect `Location` hop through `UrlPolicyValidator`, enforcing per-domain throttling (`DomainThrottleService`) and response size caps (`maxResponseBytes`).

## Document Processing & Prompt Injection
- `DocumentProcessor` enforces bounded input sizes and deterministic text normalization (`TextNormalizer`).
- AI extraction prompts (`StructuredAiClient`) isolate untrusted source text inside delimited user messages and validate structured JSON outputs against typed schemas with bounded correction retries.

## Abuse Prevention & Architecture Boundaries
- `ApiRateLimitFilter` enforces per-IP request limits on `/api/**`.
- `GovernanceService` enforces active workflow quotas, hourly AI call caps, daily AI cost budgets, and operator kill switches (`AI_ENABLED`, `ACQUISITION_ENABLED`).
- `ArchitectureBoundaryTest` (ArchUnit) verifies that API controllers do not expose JPA `@Entity` types directly and that `platform.workflow` and `outcome` modules do not depend on `api`.
