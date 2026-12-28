# NFR Requirements: U4 Knowledge

> Unit: `u4-knowledge` (Bolt B4). **Built by hand, outside the AI-DLC engine.** This file restates the NFRs that U4 must meet, with how each is checked. Targets come from `requirements.md`; the checks are what this unit actually runs.

Status values: **Met** (implemented and covered by a test in this build), **Inherited** (U1 code, unchanged, covered by U1 tests), **Partly met** (implemented, with the gap stated), **Not measured** (no target was measured in this build).

| ID | Requirement | Target | Source | Status | Evidence |
|---|---|---|---|---|---|
| NFR2.1 | End-to-end successful search latency (query embedding + Qdrant + PostgreSQL catalogue lookup) | P95 under 200 ms on completed searches | NFR2 | Not measured | Timer `travel-agent.rag.search.duration` records only completed searches (`KnowledgeRetrievalService.run` records after all steps succeed). Includes external query embedding (provider timeout 30 s) and PostgreSQL lookup. No load test run |
| NFR5.1 | Load API latency envelope | P95 under 500 ms for documents that fit in one embedding batch (up to ~83 KB at 1,000-char chunks with 150-char overlap, max 100 chunks per batch) | NFR5 | Not measured | One embedding call per batch (provider timeout 30 s, batch size 100) and one Qdrant write (timeout 5 s). Files larger than ~83 KB (~13 batches for a 1 MiB file) make multiple sequential provider calls and are outside the 500 ms envelope. No load timer is implemented |
| NFR6.1 | Qdrant-only retrieval latency | P95 under 150 ms from Qdrant | NFR6 | Not measured | No Qdrant-only timer exists in `src/main` or `src/test` (`travel-agent.rag.qdrant.duration` is not implemented). Single Qdrant query, payload returned with hit, no second round trip per hit |
| NFR3.1 | Embedding success rate (SLI: per `KnowledgeEmbedder.embed` operation) | At least 99.5% over a rolling 5-minute window: successful embed operations / (successful + failed embed operations) | NFR3 | Not measured | `KnowledgeEmbedder.embed` calls `factory.client().embed` once per operation and increments `travel-agent.embedding.error` (tag `code`) once on `EmbeddingException`, aborting the operation on first batch failure. A total-attempts counter is not implemented, so the exact percentage cannot be computed from current meters |
| NFR11.1 | Memory per knowledge-API request | Below 50 MB | NFR11 | Not measured | Upload capped at 1 MiB (`max-upload-bytes`); text held once; no full-collection read. Not profiled |
| NFR11.2 | Qdrant storage capacity under no-purge retention | Raw vectors + payload fit within 10 GiB PVC with at least 20% headroom target | NFR11, BR4.18 | Not measured | 1,536-dimension float32 vectors are ~6 KB each before index overhead. At ~120 chunks per 1 MiB document (~6 KB/vector), 10 GiB holds roughly 1.7 M vectors (~14,000 max-size documents) in raw vectors alone. No-purge retention (BR4.18) means capacity depends on accumulated documents; no usage alert is configured |
| NFR14.1 | Named U4 meters exported | `travel-agent.rag.search.duration` (Timer), `travel-agent.embedding.error` (Counter, tag `code`), `travel-agent.vector.search.ratio` (Gauge) | NFR14 | Partly met | These three meters exist in `KnowledgeMetrics` and are registered in tests (`KnowledgeMetrics` path and `theSearchRatioCountsSearchesThatFoundACurrentMatch`). Export through U1 OpenTelemetry wiring not checked end to end. `travel-agent.rag.qdrant.duration`, `travel-agent.knowledge.load.duration` and `travel-agent.embedding.attempts` are not implemented |
| CR2.2 | Collection by provider and model | Dimension mismatch refuses start | CR2.2 | Met | Collection name carries provider, model and dimension; startup check (`KnowledgeStartupCheckTest`); `KnowledgeFlowIT` creates the collection with Qdrant 1.15 |
| CR3.2 | Input type | Every call names DOCUMENT or QUERY | CR3.2 | Met | Type is a required argument of the shared client; knowledge code passes it on every call (`DocumentServiceTest`, `KnowledgeRetrievalServiceTest`) |

## Scalability

U4 contributes to NFR1, NFR8, NFR9 and NFR10 because `retrieveForPlan` (contract C7) runs synchronously inside FR2.2 plan generation.

| ID | Requirement | Target | Source | Status | Evidence |
|---|---|---|---|---|---|
| NFR1.1 | Knowledge retrieval share of plan generation budget | U4 retrieval P95 < 200 ms under normal provider conditions supports NFR1 (plan generation P95 < 2 s) | NFR1, FR2.2 | Not measured | Reconciliation with timeouts: embedding provider timeout is 30 s and Qdrant timeout is 5 s, while planning's `knowledge-timeout` is 5 s. If retrieval exceeds 5 s, planning's knowledge call times out and handles the failure per FR5.4 / planning rules rather than failing plan generation. U4's 200 ms P95 is achievable only when the external embedding call responds well inside its 30 s timeout |
| NFR8.1 | Concurrent knowledge operations | Target envelope bounded by current Hikari pool (`maximum-pool-size: 10`) and external embedding provider rate limits; 1,000 concurrent users is a stretch goal requiring pool/provider scaling | NFR8 | Not measured | Each search uses external embedding (30 s timeout), one Qdrant HTTP call (5 s timeout) and PostgreSQL lookup (Hikari pool size 10 limits concurrent DB queries). Current pool sizing cannot sustain 1,000 simultaneous DB queries; requests queue for DB connections |
| NFR9.1 | Knowledge retrieval throughput | Throughput bounded by external embedding provider rate limits and Hikari pool size 10; 1,000 RPS is not achievable with current pool/provider limits without horizontal scaling | NFR9 | Not measured | Retrieval makes one external embedding call plus Qdrant and PostgreSQL calls. No load test was run |
| NFR10.1 | Error rate under load | Below 0.5% under the verified load envelope supported by current Hikari pool (10 connections) and provider rate limits | NFR10 | Not measured | Failures surface as `EMBEDDING_UNAVAILABLE` (503, counted by `travel-agent.embedding.error`) or `VECTOR_STORE_UNAVAILABLE` (503). No load test establishes the envelope |

## Security

| ID | Requirement | Target | Source | Status | Evidence |
|---|---|---|---|---|---|
| NFR15.1 | Authentication and role check | Every knowledge endpoint needs a token and Administrator role | BR4.1, NFR15 | Met | Role check before any file read (BR4.1) |
| NFR15.2 | Qdrant API key handling | Optional key read from environment (`QDRANT_API_KEY`), sent only as `api-key` header, redacted in `toString` | NFR15 | Met | `KnowledgeProperties.Qdrant` and `QdrantVectorStore` redact the key; never logged |
| NFR15.3 | Content rendering | Extracted text rendered as text on screen, never as HTML | BR4.1, NFR15 | Met | UI renders text only |
| NFR15.4 | Embedding provider key protection | Embedding key not logged; provider key requirement follows CR3.1 (OpenAI key only when OpenAI is chat or embedding provider; `VOYAGE_API_KEY` when embedding provider is `voyage`) | NFR15, CR3.1 | Met | Shared client never logs key; startup key checks follow CR3.1 |
| NFR15.5 | Network isolation | Qdrant reachable only from application pods when NetworkPolicy is enabled | NFR15 | Inherited | NetworkPolicy is rendered only when `networkPolicy.enabled` and `qdrant.enabled` are true (see `infrastructure-design.md`). When NetworkPolicy is disabled, Qdrant relies on cluster networking without NetworkPolicy isolation |

## Reliability

- A failed embedding or vector write leaves nothing visible (BR4.4, BR4.8).
- A failed replace keeps the previous revision (BR4.10).
- Stale vectors are invisible to readers (BR4.11).
- An unreachable Qdrant at startup refuses to start (BR4.9), so the application is not reported as running with no knowledge base.

## Not covered by this unit

- Re-embedding of an existing collection when the provider or model changes (open item 13 in `open-items.md`, still open).
- Backup and restore of Qdrant data (the chart's storage is a PersistentVolumeClaim; the backup policy is not set here).
