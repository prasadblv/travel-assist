# NFR Requirements: U4 Knowledge

> Unit: `u4-knowledge` (Bolt B4). **Built by hand, outside the AI-DLC engine.** This file restates the NFRs that U4 must meet, with how each is checked. Targets come from `requirements.md`; the checks are what this unit actually runs.

| NFR | Target (requirements) | How U4 meets it | How it is checked | Verified here |
|---|---|---|---|---|
| NFR2 Vector search | P95 under 200 ms | One Qdrant query per search; post-filter against the catalogue is one indexed lookup | Timer `travel-agent.rag.search.duration` recorded on every search | Not measured under load. The timer exists; no latency test was run against a production-sized collection |
| NFR3 Embedding success | At least 99.5% | Embedding failures are refused with a clear 503 and counted by code; no retry loop that could hide failures | Counter `travel-agent.embedding.error` with tag `code`; unit tests for each failure path | The success rate is a production measure; not measured here |
| NFR5 Load API | P95 under 500 ms | The load is one embedding call per request (chunks sent as one batch, within the provider batch size) and one Qdrant write | Not timed | Not verified |
| NFR6 Retrieval | P95 under 150 ms from Qdrant | Single query, payload returned with the hit, no second round trip per hit | Same timer as NFR2 | Not verified |
| NFR11 Memory per request | Below 50 MB | Upload capped at 1 MiB; text held once; no full-collection read | Reasoned from the caps; not profiled | Not verified |
| NFR14 Metrics | Named metrics exported | `travel-agent.rag.search.duration` (Timer), `travel-agent.embedding.error` (Counter, `code`), `travel-agent.vector.search.ratio` (Gauge) | Unit test `KnowledgeMetrics` path and `theSearchRatioCountsSearchesThatFoundACurrentMatch` | Registered in the meter registry in tests; export through the existing OpenTelemetry wiring (U1) not checked end to end |
| CR2.2 Collection by provider and model | Dimension mismatch refuses start | Collection name carries provider, model and dimension; startup check | `KnowledgeStartupCheckTest`; `KnowledgeFlowIT` creates the collection | Verified with a real Qdrant 1.15 container |
| CR3.2 Input type | Every call names DOCUMENT or QUERY | Type is a required argument of the shared client; knowledge code passes it on every call | `DocumentServiceTest`, `KnowledgeRetrievalServiceTest` assert the type | Verified in unit tests with a fake client |

## Security

- Every knowledge endpoint needs a token and the Administrator role (BR4.1).
- The Qdrant API key is optional, read from the environment, sent only as a request header, and never printed (`toString` redacts it).
- Extracted text is rendered as text on the screen, never as HTML.
- The embedding key is not logged (shared client).
- Qdrant is reachable only from the application pods through a NetworkPolicy (see `infrastructure-design.md`).

## Reliability

- A failed embedding or vector write leaves nothing visible (BR4.4, BR4.8).
- A failed replace keeps the previous revision (BR4.10).
- Stale vectors are invisible to readers (BR4.11).
- An unreachable Qdrant at startup refuses to start (BR4.9), so the application is not reported as running with no knowledge base.

## Not covered by this unit

- Re-embedding of an existing collection when the provider or model changes (open item 13 in `open-items.md`, still open).
- Backup and restore of Qdrant data (the chart's storage is a PersistentVolumeClaim; the backup policy is not set here).
