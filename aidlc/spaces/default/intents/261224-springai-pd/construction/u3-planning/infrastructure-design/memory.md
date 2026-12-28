<!-- INVARIANT: examples are single-line HTML comments so a fresh template parses to total=0 (MEMORY_EMPTY). Do NOT un-comment or split across lines. t100 guards this. -->
> This file is kept up to date automatically while the stage runs.

## Interpretations
2026-12-28 — U3 infrastructure-design: new PostgreSQL schemas for plans/conversations; inherits U1's core services and container image.

## Deviations
None.

## Tradeoffs
New database schemas add operational overhead; offset by dedicated plan service isolation.

## Open questions
None.