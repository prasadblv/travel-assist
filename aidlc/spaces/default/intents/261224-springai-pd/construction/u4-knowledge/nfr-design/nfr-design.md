# NFR Design: U4 Knowledge

> Unit: `u4-knowledge` (Bolt B4). **Built by hand, outside the AI-DLC engine.** This file records the design choices that meet the NFRs in `nfr-requirements.md`.

## Patterns used

| Concern | Pattern | Where |
|---|---|---|
| Vector store boundary | Interface `KnowledgeVectorStore` with one adapter, `QdrantVectorStore`, over the Qdrant REST API using the JDK `HttpClient` (no new dependency, matching the LLM and embedding adapters) | `knowledge/KnowledgeVectorStore.java`, `QdrantVectorStore.java` |
| Catalogue boundary | Interface `KnowledgeDocumentStore`, adapter `JdbcKnowledgeDocumentStore` (JdbcClient, row lock with `FOR UPDATE`) | `knowledge/` |
| Failure translation | Every adapter failure becomes a stable code at the service edge: embedding to `EMBEDDING_UNAVAILABLE`, vector store to `VECTOR_STORE_UNAVAILABLE`; the provider's body never reaches the caller | `KnowledgeErrors`, `KnowledgeEmbedder`, `QdrantVectorStore` |
| Two-phase write | Vectors first, then catalogue row; cleanup on failure; for replace, the old revision is removed after commit | `DocumentService` |
| Visibility by revision | Retrieval joins hits to the catalogue and keeps only the current revision | `KnowledgeRetrievalService.currentMatches` |
| Opaque paging | Keyset cursor on `(loaded_at, document_id)`, Base64url-encoded; index `knowledge_document_loaded_at_idx` | `DocumentCursor`, migration V2 |
| Fail loud at start | `ApplicationRunner` refuses to start on dimension mismatch or unreachable Qdrant | `KnowledgeStartupCheck` |
| Size control | Servlet multipart limit 2 MB; the service enforces 1 MiB and names the file field | `application.yml`, `DocumentReader`, `KnowledgeExceptionHandler` |

## Limits that bound the NFRs

| Limit | Value | Reason |
|---|---|---|
| Upload size | 1,048,576 bytes | NFR5 and NFR11 |
| Chunk size and overlap | 1,000 and 150 characters | Keeps each embedding small; overlap keeps sentences whole across a boundary (decision D-U4-3) |
| Chunks per embedding call | The shared client sends chunks in batches of the configured batch size (100 by default); a large document makes several calls | Bounds each embedding call (NFR5) |
| Qdrant write batch | 100 points per request (`QdrantVectorStore.WRITE_BATCH`) | Bounds request size |
| Top k | default 5, range 1 to 20 | Bounds the search result (NFR2, NFR6) |
| Query length | 1,000 characters | Bounds the embedding input |
| Page size | default 20, range 1 to 100 | Bounds the list (NFR5) |
| Qdrant request timeout | 5 seconds (`app.knowledge.qdrant.timeout`) | A slow index fails fast with 503 |
| Excerpt | 300 characters | Bounds the response |

## Observability

- Timer `travel-agent.rag.search.duration`: one search, including the embedding call.
- Counter `travel-agent.embedding.error`, tag `code`: each failed embedding call.
- Gauge `travel-agent.vector.search.ratio`: share of searches that found at least one current match.

## Security design

- Role check before any file read (BR4.1, BR4.19).
- The Qdrant key is read from `QDRANT_API_KEY` (optional), sent as the `api-key` header, and redacted in `toString`.
- The chart creates no Qdrant key (see `infrastructure-design.md`).
