# Infrastructure Specification: U5 External Information

> Unit: `u5-external-info` (Bolt B5). U5 adds no infrastructure; inherits U1's chart, secrets, environment variables, database, and container image unchanged.

| Area | Specification | Owner |
|---|---|---|
| Container image | Java 21 runtime, non-root user | U1 (inherited) |
| Helm chart | Values, Secret, ConfigMap unchanged | U1 (inherited) |
| Database | None (U5 owns no tables) | N/A |
| Management port | Liveness/readiness probes inherited | U1 |
| Third-party API calls | HTTPS to OpenWeatherMap, Booking.com, Google Places | U5 (per-request) |
