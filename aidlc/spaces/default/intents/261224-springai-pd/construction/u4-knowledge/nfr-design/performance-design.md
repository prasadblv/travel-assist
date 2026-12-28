# Performance Design: U4 Knowledge

> Unit: `u4-knowledge` (Bolt B4). Design patterns for NFR2.1, NFR5.1 and NFR6.1 from `performance-requirements.md` and `functional-spec.md`.

Sources: `performance-requirements`, `tech-stack-decisions`, `functional-spec`.

| Concern | Pattern | Implementation |
|---|---|---|
| Qdrant query optimization | Single vector search with payload returned in one round trip; no per-hit secondary fetches except one batched PostgreSQL current-revision lookup | `QdrantVectorStore`, `KnowledgeRetrievalService.currentMatches` |
| Batching | Embedding batches of 100 chunks (`batch-size`); Qdrant write batches of 100 points (`WRITE_BATCH`) | `EmbeddingClient`, `QdrantVectorStore` |
| Keyset pagination | Cursor on `(loaded_at, document_id)` avoids offset scans; index `knowledge_document_loaded_at_idx` | `DocumentCursor`, migration V2 |
| Timeout bounds | Qdrant request timeout 5 s; embedding provider timeout 30 s; planning knowledge-timeout 5 s | `application.yml` |
| Size limits | Upload capped at 1 MiB; query length capped at 1,000 chars; top k default 5 (range 1-20); excerpt 300 chars | `KnowledgeProperties`, `DocumentReader` |
