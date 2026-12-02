# ADR-0004: Discovery, HTTP/Browser Acquisition, and SSRF Policy

- **Status:** Accepted
- **Date:** 2026-12-02
- **Phase:** Phase 3 — Discovery & Acquisition Engine

## Context
Phase 3 introduces web search discovery and URL acquisition. Fetching arbitrary URLs introduces SSRF, DNS rebinding, unbounded response size, redirect-to-internal, and per-domain overload risks.

## Decision
1. **Centralized URL Policy (`UrlPolicyValidator`):** All candidate URLs and every redirect hop are validated before network access:
   - Only `http` and `https` schemes are permitted; userinfo (`user:pass@host`) is rejected.
   - `localhost`, `*.localhost`, `*.local`, `*.internal`, and cloud metadata hosts (`169.254.169.254`, `metadata.google.internal`) are rejected.
   - DNS resolution is checked against loopback, link-local, site-local/private, multicast, CGNAT (`100.64.0.0/10`), and IPv6 ULA (`fc00::/7`) ranges.
   - Configurable domain allow/block lists (`syllect.acquisition.allowed-domains`, `blocked-domains`).
2. **HTTP First, Explicit Browser Fallback:** `HttpAcquisitionClient` uses Java `HttpClient` with `Redirect.NEVER` (manual hop revalidation up to `maxRedirects`), response size cap (`maxResponseBytes`), and SHA-256 content hashing. Jsoup (`HtmlParser`) extracts title, canonical URL, metadata, text excerpt, and links. Playwright (`PlaywrightBrowserAcquisitionClient`) is invoked only when `allowBrowserFallback=true` and static HTML indicates JS rendering is required, with sub-request route filtering via `UrlPolicyValidator` and no stealth/anti-bot bypass.
3. **Domain Throttling & Budgets:** `DomainThrottleService` enforces per-domain concurrency (`maxConcurrentPerDomain`), minimum inter-request delay (`minDomainDelayMs`), and per-workflow-run domain request caps (`maxRequestsPerDomainPerRun`).
4. **Search Provider Abstraction:** `SearchProvider` normalizes results into `SearchResult`, with `SerperSearchProvider` configured via `SERPER_API_KEY`.

## Consequences
- Discovery and acquisition are bounded, traceable in `sources`, and safe against SSRF and runaway domain crawling.
- Future phases (document extraction, entity resolution) can consume persisted `SourceEntity` records without duplicating fetch/policy logic.
