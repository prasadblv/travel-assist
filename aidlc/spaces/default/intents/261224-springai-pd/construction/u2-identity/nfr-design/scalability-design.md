# Scalability Design: U2 Identity

> Unit: `u2-identity` (Bolt B2). Built from `nfr-requirements/scalability-requirements.md`. No U2-specific scalability design beyond the shared application shell targets.

U2 endpoints scale with the shared application shell (U1): NFR8 (1,000 concurrent users) and NFR9 (1,000 requests per second sustained). Account creation and password change are single-database-statement operations with no cross-service calls.
