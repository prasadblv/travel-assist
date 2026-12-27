# Reliability Requirements: U1 Walking Skeleton

> Unit: `u1-walking-skeleton`. Q4 A: no availability target for the skeleton.

| ID | Requirement | Rule or source |
|---|---|---|
| NFR4.1 (R1.1) | The application does not start without its signing key or, in development, its fixture passwords | BR1.10, BR1.11 |
| NFR4.2 (R1.2) | Database failures return a clear error and do not leave a half-written conversation | Functional Design, error table |
| NFR4.3 (R1.3) | Restart does not lose stored users or conversations; tokens stay valid across a restart while the signing key is unchanged, and a changed key ends them | BR1.11, NFR15 |
| NFR4.4 (R1.4) | The purge scheduler runs daily on every replica, but only one run does the work: it takes a PostgreSQL advisory lock first, and the purge is idempotent, so a second run deletes nothing new. A failure is logged, not silent | A-4, contract C9 |
| NFR4.5 (R1.5) | Liveness and readiness probes are served on a separate management port that the ingress does not route; they do not need a token | Tech stack (Health probes), FR1.4 |
