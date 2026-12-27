# Reliability Design: U1 Walking Skeleton

> Unit: `u1-walking-skeleton`. Built from `nfr-requirements/reliability-requirements.md` (R1.1 to R1.5).

| Concern | Design | Requirement |
|---|---|---|
| Database down | Fail fast with 503 DATABASE_UNAVAILABLE; no retry (Q1 A); nothing written | BR1.13, R1.2 |
| Startup checks | Missing signing key, or development fixture passwords that fail the rule, stop the application at startup | R1.1, BR1.10, BR1.14 |
| Restart | Data is in PostgreSQL; tokens survive a restart while the key is unchanged | R1.3 |
| Purge | Daily schedule; advisory lock; idempotent delete; failures logged | R1.4 |
| Probes | Liveness and readiness on the management port; readiness fails when the database is unreachable | R1.5 |
| Circuit breaker | None in this unit (Q3 A) | Q3 |
