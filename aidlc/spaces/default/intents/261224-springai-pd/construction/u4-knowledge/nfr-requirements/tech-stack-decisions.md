# Tech Stack Decisions: U4 Knowledge

> Unit: `u4-knowledge` (Bolt B4). Derived from `nfr-design.md` and `functional-design/`.

- Embedding provider: OpenAI `text-embedding-3-small` (1,536 dimensions), per FR3.2.
- Vector store: Qdrant, accessed over REST using JDK `HttpClient` (no new dependency).
- Vector store interface: `KnowledgeVectorStore` with adapter `QdrantVectorStore`.
- Catalogue store: `KnowledgeDocumentStore` with adapter `JdbcKnowledgeDocumentStore` (JdbcClient, row lock with `FOR UPDATE`).
- Chunking: 1,000 character chunks with 150 character overlap.
- Top k: default 5, range 1 to 20.
- Page size: default 20, range 1 to 100 (keyset cursor on `(loaded_at, document_id)`).
- Upload size limit: 1 MiB (service-enforced), servlet multipart limit 2 MB.
- Qdrant request timeout: 5 seconds (`app.knowledge.qdrant.timeout`).
