# ADR-0002: Authentication, Password Handling, and Session Strategy

- **Status:** Accepted
- **Date:** 2026-12-02
- **Phase:** Phase 1 — Application Foundation

## Context
Syllect is a solo-operator modular monolith with a React SPA (`frontend/`) and a Spring Boot REST API (`backend/`) served on the same origin in production and via Vite's `/api` proxy in local development. Phase 1 requires user authentication, secure password handling, and protection against unauthorized access and CSRF.

## Decision
1. **Password Hashing:** Use Spring Security's `BCryptPasswordEncoder` (adaptive cost factor) to hash all user passwords before persisting to `users.password_hash`. Plaintext passwords are never persisted or logged.
2. **Session Strategy:** Use stateful HTTP sessions (`HttpSessionSecurityContextRepository`) backed by `HttpOnly`, `SameSite=Lax` session cookies (`server.servlet.session.cookie`). Unauthenticated requests to protected `/api/**` endpoints receive a structured `401 Unauthorized` JSON response.
3. **CSRF Protection:** Enable Spring Security CSRF protection using `CookieCsrfTokenRepository.withHttpOnlyFalse()` and `CsrfTokenRequestAttributeHandler` (with `XSRF-TOKEN` cookie and `X-XSRF-TOKEN` header). `/api/auth/login` and `/api/auth/register` are exempt so unauthenticated clients can establish a session; all authenticated mutating requests require a valid CSRF token, and `/api/auth/csrf` exposes token initialization.
4. **Ownership Enforcement:** All project and research run queries and mutations filter by `ownerId` from the authenticated `SyllectUserPrincipal`. Access to another user's resource returns `404 Not Found` to avoid leaking resource existence.

## Consequences
- No JWT signing/refresh/revocation infrastructure is needed for Phase 1.
- Session invalidation on `POST /api/auth/logout` is immediate.
- If third-party API clients or mobile apps are introduced later, bearer-token auth can be added alongside session auth via a separate ADR.
