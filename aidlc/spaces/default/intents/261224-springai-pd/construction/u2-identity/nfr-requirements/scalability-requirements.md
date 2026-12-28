# Scalability Requirements: U2 Identity

> Unit: `u2-identity` (Bolt B2). Built from `functional-spec` (account endpoint scaling). Built by hand, outside the AI-DLC engine, on 2026-12-25. No U2-specific scalability requirements beyond the shared application-level targets.

No U2-specific scalability requirements are defined. Account endpoints scale with the shared application shell (U1) and are covered by the application-level concurrency target (NFR8: 1,000 concurrent users) and throughput target (NFR9: 1,000 requests per second sustained).
