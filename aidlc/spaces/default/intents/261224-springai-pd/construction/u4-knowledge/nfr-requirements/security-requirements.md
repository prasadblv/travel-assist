# Security Requirements: U4 Knowledge

> Unit: `u4-knowledge` (Bolt B4). Derived from `nfr-requirements.md` and `rules.md`.

| ID | Requirement | Target | Source | Status | Evidence |
|---|---|---|---|---|---|
| NFR15.1 | Authentication and role check | Every knowledge endpoint needs a token and Administrator role | BR4.1, NFR15 | Met | Role check before any file read (BR4.1) |
| NFR15.2 | Qdrant API key handling | Optional key read from environment (`QDRANT_API_KEY`), sent only as `api-key` header, redacted in `toString` | NFR15 | Met | `KnowledgeProperties.Qdrant` and `QdrantVectorStore` redact the key; never logged |
| NFR15.3 | Content rendering | Extracted text rendered as text on screen, never as HTML | BR4.1, NFR15 | Met | UI renders text only |
| NFR15.4 | Embedding provider key protection | Embedding key not logged; provider key requirement follows CR3.1 (OpenAI key only when OpenAI is chat or embedding provider; `VOYAGE_API_KEY` when embedding provider is `voyage`) | NFR15, CR3.1 | Met | Shared client never logs key; startup key checks follow CR3.1 |
| NFR15.5 | Network isolation | Qdrant reachable only from application pods when NetworkPolicy is enabled | NFR15 | Inherited | NetworkPolicy rendered only when `networkPolicy.enabled` and `qdrant.enabled` are true (see `infrastructure-design.md`). When disabled, Qdrant relies on cluster networking without NetworkPolicy isolation |
