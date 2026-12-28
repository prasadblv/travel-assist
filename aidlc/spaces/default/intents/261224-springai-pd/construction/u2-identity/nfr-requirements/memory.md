<!-- INVARIANT: examples are single-line HTML comments so a fresh template parses to total=0 (MEMORY_EMPTY). Do NOT un-comment or split across lines. t100 guards this. -->
> This file is kept up to date automatically while the stage runs.

## Interpretations
2026-12-28 — U2 adds NFR2.x security requirements on top of U1's NFR set; no new tables or indexes beyond U1's `app_user`.

## Deviations
2026-12-28 — Single consolidated nfr-requirements.md was split into category files (security, reliability, observability, performance, scalability) to match the stage's produces contract.

## Tradeoffs
2026-12-28 — No U2-specific scalability requirements; U2 inherits the application-level concurrency and throughput targets from U1.

## Open questions
None.
