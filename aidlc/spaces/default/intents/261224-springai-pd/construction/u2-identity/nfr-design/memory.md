<!-- INVARIANT: examples are single-line HTML comments so a fresh template parses to total=0 (MEMORY_EMPTY). Do NOT un-comment or split across lines. t100 guards this. -->
> This file is kept up to date automatically while the stage runs.

## Interpretations
2026-12-28 — U2 nfr-design patterns P1-P5 map to NFR2.x and NFR4.x requirements. U2 consumes U1's TokenService and AdministratorCheck through contracts C5 and C6.

## Deviations
2026-12-28 — The single consolidated nfr-design.md was split into category design files (security, reliability, performance, scalability, observability) plus logical-components to match the stage's produces contract.

## Tradeoffs
2026-12-28 — No U2-specific scalability design; U2 inherits application-level targets from U1.

## Open questions
None.
