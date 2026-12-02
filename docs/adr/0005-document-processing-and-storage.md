# ADR-0005: Document Processing, Normalization, and Artifact Storage

- **Status:** Accepted
- **Date:** 2026-12-02
- **Phase:** Phase 4 — Processing & Extraction Pipeline

## Context
Acquired web pages and documents must be validated, normalized, and sectioned into traceable units for downstream entity resolution and evidence/claim modeling (Phase 5) and AI extraction (Phase 6), without retaining unnecessary raw HTML indefinitely.

## Decision
1. **MIME Detection & Validation:** Use Apache Tika (`tika-core`) for content-type detection combined with declared headers. Enforce configurable byte limits (`syllect.processing.max-bytes`), PDF page limits (`max-pdf-pages`), and section/chunk limits (`max-sections`, `max-chunk-chars`). Empty, oversized, malformed, or unsupported files are recorded with `FAILED` or `UNSUPPORTED` status and an explicit `failure_reason`.
2. **Format-Specific Parsers:**
   - **HTML:** Jsoup parses title, language, metadata, links, and heading-delimited sections (`section:<idx>`).
   - **PDF:** Apache PDFBox (`pdfbox`) extracts document metadata and page-by-page text with `page:<n>` locators.
   - **Plain text/Markdown/CSV/JSON:** BOM-aware UTF decoding and normalized chunking (`chunk:<idx>`).
3. **Storage & Retention Abstraction:** `ArtifactStorage` (`LocalArtifactStorage` with path-traversal protection) stores binary artifacts (e.g., PDFs) when `retain-binary-artifacts=true`. Raw HTML bodies are not persisted when `retain-raw-html=false` (default); only normalized sections, metadata, links, and a bounded preview are stored in PostgreSQL.
4. **Deterministic Extraction First:** `DeterministicStructuredExtractor` (`processing.extract`) produces schema-validated structured outputs prior to Phase 6 AI-backed extraction.

## Consequences
- Every processed document retains `processing_version`, `content_hash`, and section `locator`s linked back to its `SourceEntity`.
- Local filesystem storage can later be swapped for S3-compatible object storage behind `ArtifactStorage`.
