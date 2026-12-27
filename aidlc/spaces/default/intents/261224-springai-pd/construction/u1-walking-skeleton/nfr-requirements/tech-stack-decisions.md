# Tech Stack Decisions: U1 Walking Skeleton

> Unit: `u1-walking-skeleton`. Built from `inception/requirements-analysis/requirements.md` and `inception/contract-design/contract-summary.md`, and the answers Q1 to Q5 (all A).

| Decision | Choice | Why | Source |
|---|---|---|---|
| Language and runtime | Java 21 | Requirements constraints (`requirements.md`, Technical) | requirements |
| Framework | Spring Boot 4.1.x | Requirements constraints; the team's `team.md` names Java and Spring Boot but no version | requirements |
| Security | Spring Security | Login, role checks, and filter chain for Bearer tokens | FR1.2, FR1.4 |
| Token library | Spring Security's built-in JWT support (Nimbus) | No extra dependency; standard JWT signing and validation | FR1.2, Q2 A |
| AI framework | Spring AI | Chat model access for the planning flow (used from U3; the skeleton uses a fixed reply) | FR2.1, FR2.2 |
| Database | PostgreSQL 15 | Users, tokens, conversations, plans | requirements (Technical), Domain Design |
| Schema changes | Flyway | Versioned, repeatable schema changes | Build practice |
| Password hashing | BCrypt | Stored hashes only | FR1.3, BR1.1 |
| Observability | JSON logs; OpenTelemetry Java 1.16 with the OTLP exporter for traces and metrics | Traces for 100% of requests, metrics named in NFR14 | NFR12, NFR14, requirements (Technical), Q3 A |
| Packaging | Container image run by Kubernetes; Helm chart in `deploy/helm/travel-assistant/` | Deployment | Helm work to date |
| Edge | HTTPS terminated at the ingress (cert-manager, Let's Encrypt): TLS 1.2 or later, HTTP/2 enabled; HTTP inside the cluster | Transport security | NFR13, Q5 A |
| Health probes | Liveness and readiness on a separate management port that the ingress does not route; the Kubernetes Service exposes only the application port; a NetworkPolicy restricts the management port to the cluster's probe and monitoring traffic | Kubernetes probes cannot send a token; the public API still requires one (FR1.4) | R1.5, FR1.4 |
| Hosting (carried over) | PostgreSQL 15 and Qdrant run in the cluster as subcharts of the Helm umbrella chart (`deploy/helm/travel-assistant/`) | Already in the chart; external hosting can replace them later without code changes | Helm chart; Delivery Planning external-dependency map |

## Notes
- Test-only fixtures use development-profile settings (BR1.10). Production has no fixture accounts.
- Versions are pinned in Build, not here.
- Qdrant 1.15.x applies from U4 (`requirements.md`, Technical).
