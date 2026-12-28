# Logical Components: U4 Knowledge

> Unit: `u4-knowledge` (Bolt B4). Logical infrastructure component inventory from `functional-spec.md` and `tech-stack-decisions.md`.

Sources: `functional-spec`, `tech-stack-decisions`, `performance-requirements`, `security-requirements`, `scalability-requirements`, `reliability-requirements`, `observability-requirements`.

| Component | Responsibility | Failure Domain | Blast Radius |
|---|---|---|---|
| Knowledge API controllers (`KnowledgeAdminController`) | Load, retrieve, delete, list knowledge documents for Administrators | Application pod | Administrator knowledge management operations |
| `DocumentService` | Orchestrates chunking, embedding, vector writes, catalogue writes, replace/delete transactions | Application pod | Single document write transaction |
| `KnowledgeRetrievalService` / `KnowledgeRetrieval` | Embeds queries, runs Qdrant search, filters to current revision | Application pod | Query / plan-generation knowledge lookup |
| `KnowledgeEmbedder` + shared embedding client | Calls external embedding provider (OpenAI or Voyage) with input type | External provider + HTTP client | Embedding operations; failures mapped to 503 |
| `QdrantVectorStore` (`KnowledgeVectorStore`) | Qdrant REST adapter for vector upsert/search/delete/collection creation | Qdrant cluster / network | Vector operations; failures mapped to 503 |
| `JdbcKnowledgeDocumentStore` (`KnowledgeDocumentStore`) | PostgreSQL catalogue store (JdbcClient, row locks, keyset cursor) | PostgreSQL + Hikari pool | Catalogue metadata operations |
| `KnowledgeStartupCheck` | Startup collection creation and dimension/reachability check | Application startup | Fails pod startup on Qdrant/dimension mismatch |
| `KnowledgeMetrics` | Micrometer metrics registration | Application pod | Metrics recording (non-blocking) |
