# Observability Design: U4 Knowledge

> Unit: `u4-knowledge` (Bolt B4). Design for NFR14.1 from `observability-requirements.md`.

Sources: `observability-requirements`, `tech-stack-decisions`.

| Meter | Type | Tags / Description |
|---|---|---|
| `travel-agent.rag.search.duration` | Timer | End-to-end successful search duration (query embedding + Qdrant + PostgreSQL lookup). Recorded on completed searches only |
| `travel-agent.embedding.error` | Counter | Tag `code` (e.g. `TIMEOUT`, `UNAVAILABLE`). Incremented once per failed `KnowledgeEmbedder.embed` operation |
| `travel-agent.vector.search.ratio` | Gauge | Share of searches that returned at least one current match |

All meters are registered through Micrometer `MeterRegistry` in `KnowledgeMetrics` and exported via the application OpenTelemetry wiring inherited from U1. No text, key or document ID is included in metrics.
