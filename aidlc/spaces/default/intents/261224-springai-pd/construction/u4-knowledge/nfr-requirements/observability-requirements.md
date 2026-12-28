# Observability Requirements: U4 Knowledge

> Unit: `u4-knowledge` (Bolt B4). Derived from `nfr-requirements.md`.

| ID | Requirement | Target | Source | Status | Evidence |
|---|---|---|---|---|---|
| NFR14.1 | Named U4 meters exported | `travel-agent.rag.search.duration` (Timer), `travel-agent.embedding.error` (Counter, tag `code`), `travel-agent.vector.search.ratio` (Gauge) | NFR14 | Partly met | These three meters exist in `KnowledgeMetrics` and are registered in tests. Export through U1 OpenTelemetry wiring not checked end to end. `travel-agent.rag.qdrant.duration`, `travel-agent.knowledge.load.duration` and `travel-agent.embedding.attempts` are not implemented |

Notes on measurement coverage:
- `travel-agent.rag.search.duration` records only completed (successful) searches and includes query embedding + Qdrant + PostgreSQL lookup time.
- `travel-agent.embedding.error` counts one failure per `KnowledgeEmbedder.embed` call (not per provider batch).
