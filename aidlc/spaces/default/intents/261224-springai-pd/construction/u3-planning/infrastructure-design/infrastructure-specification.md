# Infrastructure Specification: U3 Planning

> Unit: `u3-planning` (Bolt B3). U3 adds dedicated infrastructure for plan and conversation management; U1's core services unchanged.

| Area | Specification | Owner |
|---|---|---|
| Container image | Java 21 runtime, non-root user | U1 (inherited) |
| Helm chart | Values, Secret, ConfigMap for plan/conversation tables | U3 |
| Database | PostgreSQL schemas: plans, conversations (U3-owned) | U3 |
| Management port | Liveness/readiness probes for plan service | U3 |
| External calls | LLM provider (`app.llm.*` env keys) and online tools (weather/attractions/hotels per `app.external.*` settings), plus U4 knowledge via C7 | U3 |
| Routes | Planning chat and `/api/v1/travel/*` endpoints under U3 ownership (C2/C3 per contract-summary) | U3 |

Sources: `performance-design`, `security-design`, `scalability-design`, `reliability-design`, `observability-design`, `logical-components`, `components` (`components.md`), `functional-spec` (`functional-spec.md`).