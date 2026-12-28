# Code Summary: U5 External Information

> Unit: `u5-external-info` (Bolt B5). Built by hand, outside the AI-DLC engine.

## What was built
Three independent online-source adapters (weather, hotels, attractions) called through the OnlineInfo interface (contract C8). Each adapter has its own timeout; one failure does not block the others (BR5.4).

## How to run it
`./mvnw -B verify` builds and tests all units including U5's adapter tests.

## Decisions
- JDK `HttpClient` used for all adapters (no additional dependency)
- Each adapter has its own timeout (BR5.5)
- No data stored; all results per-request and ephemeral (BR5.6)

## Not verified
No real provider calls; tests use stubs.
