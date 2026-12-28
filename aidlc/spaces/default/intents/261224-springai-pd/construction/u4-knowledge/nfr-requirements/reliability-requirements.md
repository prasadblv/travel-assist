# Reliability Requirements: U4 Knowledge

> Unit: `u4-knowledge` (Bolt B4). Derived from `nfr-requirements.md`.

| ID | Requirement | Target | Source | Status | Evidence |
|---|---|---|---|---|---|
| NFR3.1 | Embedding success rate (SLI: per `KnowledgeEmbedder.embed` operation) | At least 99.5% over a rolling 5-minute window: successful embed operations / (successful + failed embed operations) | NFR3 | Not measured | `KnowledgeEmbedder.embed` calls `factory.client().embed` once per operation and increments `travel-agent.embedding.error` (tag `code`) once on `EmbeddingException`, aborting the operation on first batch failure. A total-attempts counter is not implemented, so the exact percentage cannot be computed from current meters |

- A failed embedding or vector write leaves nothing visible (BR4.4, BR4.8).
- A failed replace keeps the previous revision (BR4.10).
- Stale vectors are invisible to readers (BR4.11).
- An unreachable Qdrant at startup refuses to start (BR4.9).
