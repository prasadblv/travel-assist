# Scalability Requirements: U4 Knowledge

> Unit: `u4-knowledge` (Bolt B4). Derived from `nfr-requirements.md`.

U4 contributes to NFR1, NFR8, NFR9 and NFR10 because `retrieveForPlan` (contract C7) runs synchronously inside FR2.2 plan generation.

| ID | Requirement | Target | Source | Status | Evidence |
|---|---|---|---|---|---|
| NFR1.1 | Knowledge retrieval share of plan generation budget | U4 retrieval P95 < 200 ms under normal provider conditions supports NFR1 (plan generation P95 < 2 s) | NFR1, FR2.2 | Not measured | Embedding provider timeout is 30 s and Qdrant timeout is 5 s, while planning's `knowledge-timeout` is 5 s. If retrieval exceeds 5 s, planning's knowledge call times out and handles the failure per planning rules. U4's 200 ms P95 is achievable only when external embedding responds well inside its 30 s timeout |
| NFR8.1 | Concurrent knowledge operations | Target envelope bounded by current Hikari pool (`maximum-pool-size: 10`) and external embedding provider rate limits; 1,000 concurrent users is a stretch goal requiring pool/provider scaling | NFR8 | Not measured | Each search uses external embedding (30 s timeout), Qdrant HTTP (5 s timeout) and PostgreSQL lookup (Hikari pool 10 limits concurrent DB queries). Current pool sizing cannot sustain 1,000 simultaneous DB queries |
| NFR9.1 | Knowledge retrieval throughput | Throughput bounded by external embedding provider rate limits and Hikari pool size 10; 1,000 RPS requires horizontal scaling | NFR9 | Not measured | Retrieval makes one external embedding call plus Qdrant and PostgreSQL calls. No load test run |
| NFR10.1 | Error rate under load | Below 0.5% under the verified load envelope supported by current Hikari pool (10 connections) and provider rate limits | NFR10 | Not measured | Failures surface as `EMBEDDING_UNAVAILABLE` (503, counted by `travel-agent.embedding.error`) or `VECTOR_STORE_UNAVAILABLE` (503). No load test establishes the envelope |
| NFR11.1 | Memory per knowledge-API request | Below 50 MB | NFR11 | Not measured | Upload capped at 1 MiB (`max-upload-bytes`); text held once; no full-collection read. Not profiled |
| NFR11.2 | Qdrant storage capacity under no-purge retention | Raw vectors + payload fit within 10 GiB PVC with at least 20% headroom target | NFR11, BR4.18 | Not measured | 1,536-dim float32 vectors ~6 KB each before index overhead. At ~120 chunks per 1 MiB doc, 10 GiB holds roughly 1.7 M vectors (~14,000 max-size docs) in raw vectors alone. No usage alert configured |
