# Infrastructure Specification: U2 Identity

> Unit: `u2-identity` (Bolt B2). Built from `infrastructure-design.md`, `performance-design`, `security-design`, `scalability-design`, `reliability-design`, `observability-design`, `logical-components`, `components`, and `functional-spec`. U2 inherits U1's infrastructure specification unchanged.

| Area | Specification | Owner |
|---|---|---|
| Container image | Java 21 runtime, non-root user, health via management port | U1 (inherited) |
| Helm chart | Values, Secret, ConfigMap, Deployment, Service, Ingress, NetworkPolicy unchanged | U1 (inherited) |
| PostgreSQL | `app_user` table with unique constraints on username and email | U1 (V1__skeleton.sql) |
| Management port (8081) | Liveness and readiness probes; readiness fails when database unreachable | U1 (inherited) |
| Public routes | `/`, `/chat`, `/index.html`, `/app.js`, `/app.css`, `/favicon.ico`, `/api/v1/login` | U1 (BR1.5) |
| CI | `.github/workflows/ci.yml` runs `Identity*IT` plus `Skeleton*IT` | U2 (added) |
