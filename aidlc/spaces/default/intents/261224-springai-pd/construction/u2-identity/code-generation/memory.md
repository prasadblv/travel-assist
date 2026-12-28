<!-- INVARIANT: examples are single-line HTML comments so a fresh template parses to total=0 (MEMORY_EMPTY). Do NOT un-comment or split across lines. t100 guards this. -->
> This file is kept up to date automatically while the stage runs.

## Interpretations
2026-12-28 — U2 code-generation creates account creation, password change, and account profile endpoints on top of U1's user store and token service.

## Deviations
2026-12-28 — Code generation artifacts were created by hand outside the engine; the engine did not route u2-identity through this stage.

## Tradeoffs
2026-12-28 — No U2-specific code-generation deviations beyond the existing plan.md and unit-test-instructions.md.

## Open questions
None.
