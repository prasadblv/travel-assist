# CI/CD Pipeline: U5 External Information

> Unit: `u5-external-info` (Bolt B5). Inherits U1's CI pipeline; no new CI steps for U5.

CI runs the same `./mvnw -B verify` with Spotless, Checkstyle, JaCoCo gate, and integration tests. No U5-specific CI changes.
