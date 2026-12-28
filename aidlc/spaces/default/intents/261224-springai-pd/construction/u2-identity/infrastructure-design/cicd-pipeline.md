# CI/CD Pipeline: U2 Identity

> Unit: `u2-identity` (Bolt B2). Built from `infrastructure-design.md` (CI line change). The integration step now runs `Identity*IT` as well as `Skeleton*IT`.

| Area | Change | Reason |
|---|---|---|
| CI integration step | Adds `com.travelassistant.integration.Identity*IT` | So U2 integration tests run in CI |
| CI format/lint | None (inherited from U1) | Spotless and Checkstyle run on all modules |
| Staging deploy | None (inherited from U1) | Staging deploy on merge to `main` |
| Production approval | None (inherited from U1) | Manual production approval before deploy |
