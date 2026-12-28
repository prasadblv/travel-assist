<!-- INVARIANT: examples are single-line HTML comments so a fresh template parses to total=0 (MEMORY_EMPTY). Do NOT un-comment or split across lines. t100 guards this. -->
> This file is kept up to date automatically while the stage runs.

## Interpretations
2026-12-28 — U3 takes ownership of the `conversation` table from U1 at Bolt B5; no column renamed. `plan` table is new in U3.

## Deviations
2026-12-28 — Availability and reviews return "none found" until a data source is confirmed (open item in contract design).

## Tradeoffs
2026-12-28 — Minimum hotel rating fixed at 4, range 1 to 5, not configurable per request. Simpler for the skeleton; can be made configurable later.

## Open questions
None.
