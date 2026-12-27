# Performance Design: U1 Walking Skeleton

> Unit: `u1-walking-skeleton`. Built from `nfr-requirements/performance-requirements.md` (P1.1 to P1.3), and the request paths in `functional-design/functional-spec.md` (Workflows 1 and 4).

| Pattern | Design | Meets |
|---|---|---|
| Synchronous request path | Login, token check, and the fixed chat reply are in-process calls; no queue | P1.1, P1.2 |
| Local token check | Signature check is local; one revocation lookup per request, no cache (Q2 A) | P1.3 |
| Connection pool | Standard Spring pool for PostgreSQL, sized in Helm values; no custom pool | P1.1 to P1.3 |
| No retries on the hot path | Fail fast with 503 (Q1 A) so slow retries never add to latency | P1.1 to P1.3 |

Login cost: BCrypt at cost 12 takes tens of milliseconds per check on a server CPU. The P95 sign-in guard of 500 ms (NFR1.1) assumes one check per login and no queueing; login concurrency is limited by the server's thread pool, and a load test in Performance Validation confirms it.

Measurement: request-duration metric per route (observability-design). Targets are guards, so a breach is a reason to investigate, not a release blocker, until U3 sets the real targets.
