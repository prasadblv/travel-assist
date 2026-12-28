<!-- INVARIANT: examples are single-line HTML comments so a fresh template parses to total=0 (MEMORY_EMPTY). Do NOT un-comment or split across lines. t100 guards this. -->
> This file is kept up to date automatically while the stage runs.

## Interpretations
2026-12-28 — U2 reads `app_user` owned by U1; U2 writes through U1's user store. Dependency is U2 → U1 only (acyclic).

## Deviations
2026-12-28 — `GET /account` added as a design-added endpoint (open item 5, decision D2) to let the Account view show username and role without decoding the token in the browser.

## Tradeoffs
2026-12-28 — Password change does not revoke existing tokens (BR1.12); they stay valid until expiry. Chosen to match the skeleton's approach and avoid unexpected sign-outs.

## Open questions
None.
