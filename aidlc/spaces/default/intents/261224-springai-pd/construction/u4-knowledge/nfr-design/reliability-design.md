# Reliability Design: U4 Knowledge

> Unit: `u4-knowledge` (Bolt B4). Design for NFR3.1 and reliability rules from `reliability-requirements.md`.

Sources: `reliability-requirements`, `functional-spec`.

| Concern | Pattern | Implementation |
|---|---|---|
| Failure translation | Embedding `EmbeddingException` mapped to `EMBEDDING_UNAVAILABLE` (503) and counted by `travel-agent.embedding.error` (`code` tag). Vector store failures mapped to `VECTOR_STORE_UNAVAILABLE` (503) | `KnowledgeEmbedder`, `QdrantVectorStore`, `KnowledgeErrors` |
| Two-phase write consistency | Write vectors first, then catalogue row; clean up vectors on catalogue failure. Replace locks row (`FOR UPDATE`), writes new revision, removes old after commit | `DocumentService`, `JdbcKnowledgeDocumentStore` |
| Visibility consistency | Retrieval joins hits to catalogue and keeps only current revision; stale vectors invisible | `KnowledgeRetrievalService.currentMatches` |
| Fail-loud startup | `ApplicationRunner` verifies Qdrant reachability and collection dimension at startup; refuses start on mismatch | `KnowledgeStartupCheck` |
