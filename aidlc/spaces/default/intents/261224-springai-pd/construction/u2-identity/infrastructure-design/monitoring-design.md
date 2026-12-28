# Monitoring Design: U2 Identity

> Unit: `u2-identity` (Bolt B2). Built from `infrastructure-design.md` (no new monitoring). U2 inherits U1's observability wiring.

| Area | Change | Reason |
|---|---|---|
| Metrics | None inherited from U1 | U1's request filter wraps every request, including U2 endpoints |
| Management port probes | None | No change to readiness or liveness |
| Health checks | None inherited from U1 | Readiness fails when the database is unreachable |
