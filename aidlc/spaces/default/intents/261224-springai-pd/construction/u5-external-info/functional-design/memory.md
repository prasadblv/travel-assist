<!-- INVARIANT: examples are single-line HTML comments so a fresh template parses to total=0 (MEMORY_EMPTY). Do NOT un-comment or split across lines. t100 guards this. -->
> This file is kept up to date automatically while the stage runs.

## Interpretations
2026-12-28 — U5 owns no database tables; all data from live third-party APIs, per-request and ephemeral (BR5.6). Called only by U3 through contract C8.

## Deviations
2026-12-28 — Hotel rate limits and cost for Booking.com are open (OQ-2); not resolved until the hotel adapter is built.

## Tradeoffs
2026-12-28 — Each adapter has its own timeout; a timeout is treated as source failure, not plan failure (BR5.5).

## Open questions
None.
