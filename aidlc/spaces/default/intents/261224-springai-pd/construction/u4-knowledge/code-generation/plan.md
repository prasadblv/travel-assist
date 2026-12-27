# Code Generation Plan: U4 Knowledge

> Unit: `u4-knowledge` (Bolt B4). **Built by hand, outside the AI-DLC engine.** The plan below is the order in which the work was done. Test-after: each layer was built, then its tests were written and run (Testing Posture, team.md).

| Step | Work | Requirements | Rules |
|---|---|---|---|
| 1 | Migration `V2__knowledge.sql` (catalogue table and list index) | FR3.1, FR3.4 | BR4.10, BR4.14 |
| 2 | Settings `app.knowledge` (`KnowledgeProperties` with validation), multipart limits, `application.yml` and test profile | FR3.2, CR2.2 | BR4.7, BR4.9, BR4.13, BR4.17 |
| 3 | Collection naming with the shared `EmbeddingCollections` (`KnowledgeConfiguration`, `KnowledgeCollection`) | CR2.2 | BR4.9 |
| 4 | Qdrant REST adapter (`KnowledgeVectorStore`, `QdrantVectorStore`, `VectorStoreException`) | FR3.2, NFR2, NFR6 | BR4.8, BR4.11 |
| 5 | Catalogue adapter (`KnowledgeDocumentStore`, `JdbcKnowledgeDocumentStore`, `KnowledgeDocument`) | FR3.4 | BR4.10, BR4.12 |
| 6 | Document reading and chunking (`DocumentReader`, `TextChunker`) | US4.1 | BR4.2, BR4.3, BR4.7 |
| 7 | Error codes and embedding boundary (`KnowledgeErrors`, `KnowledgeEmbedder`, `KnowledgeMetrics`) | NFR3, NFR14 | BR4.6, BR4.16 |
| 8 | Document service: load, replace, delete, list (`DocumentService`, `DocumentCursor`, `DocumentSummary`, `DocumentPage`) | US4.1, US4.3, AC4.1.1 to AC4.1.3, AC4.3.1, AC4.3.2 | BR4.1, BR4.4, BR4.5, BR4.8, BR4.10, BR4.12, BR4.14, BR4.19 |
| 9 | Retrieval: administrator test and plan retrieval (`KnowledgeRetrieval`, `KnowledgeRetrievalService`, `KnowledgeMatch`, request and response records) | US4.2, US2.2, FR3.3, C7 | BR4.11, BR4.13, BR4.15, BR4.17 |
| 10 | Endpoints and errors (`KnowledgeAdminController`, `KnowledgeExceptionHandler`) | C4 | BR4.1, BR4.2, BR4.13, BR4.14 |
| 11 | Startup check (`KnowledgeStartupCheck`) | CR2.2 | BR4.9 |
| 12 | Screen 4 (`index.html`, `app.js`): Knowledge base view inside `/chat` | US6.3, BR1.31 pattern | BR4.1 |
| 13 | Helm: `qdrant.port`, `QDRANT_URL`, required external host, Qdrant NetworkPolicy | Infrastructure | see `infrastructure-design.md` |
| 14 | CI: unit pattern for `knowledge.*Test`, integration pattern for `Knowledge*IT`, chart render with Qdrant on and off | Build | |
| 15 | Unit tests for every layer (88 tests), integration test against real Postgres 15 and Qdrant 1.15 (7 tests) | DoD B4 | |
| 16 | Full build `./mvnw -B verify` (Spotless, Checkstyle, all tests, JaCoCo 0.80) | CR2.3 | |

## Elements added that the upstream records did not name

- The catalogue table `knowledge_document` (step 1): the list and the replace need a row to point at the current revision. It was added in the plan.
- The `revision_id` column and the revision-based visibility (steps 1, 8, 9): needed so a replace or a failed cleanup never shows stale text (BR4.11).

## Out of this plan

- The Knowledge base file types beyond `.txt` and `.md`.
- Re-embedding of an existing collection when the provider or model changes (open item 13).
