# Monitoring Design: U4 Knowledge

> Unit: `u4-knowledge` (Bolt B4). Derived from `observability-design.md` and `reliability-design.md`.

## Exported Meters (inherited from U1 OpenTelemetry/Actuator wiring)

| Meter | Type | Purpose |
|---|---|---|
| `travel-agent.rag.search.duration` | Timer | End-to-end successful search latency |
| `travel-agent.embedding.error` | Counter (tag `code`) | Failed embedding operations by error code |
| `travel-agent.vector.search.ratio` | Gauge | Share of searches returning current matches |

## Infrastructure Health

- Liveness and readiness probes on management port 8081 (`/actuator/health/liveness`, `/actuator/health/readiness`), unauthenticated only on that port.
- Startup check (`KnowledgeStartupCheck`) refuses pod startup if Qdrant is unreachable or collection dimension mismatches.
