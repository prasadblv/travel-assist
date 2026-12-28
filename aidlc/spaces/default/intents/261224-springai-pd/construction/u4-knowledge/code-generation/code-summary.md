# Code Summary: U4 Knowledge

> Unit: `u4-knowledge` (Bolt B4). Built and engine-reviewed under AI-DLC Construction; code-generation plan approved by the person and review recorded (READY). Protected files (`.gitattributes`, `.gitignore`, `AGENTS.md`, `opencode.json`, `springai-travel-assistant-spec.md`) were not edited.

## What U4 delivers

- Load, replace, delete and list of `.txt` and `.md` documents for Administrators (US4.1, US4.3).
- Administrator test query with top k and scores (US4.2).
- Internal retrieval for Planning (US2.2, C7).
- Screen 4, the Knowledge base view inside `/chat` (US6.3).
- Qdrant collection created and checked at startup (CR2.2).
- Helm and CI changes for Qdrant (see `infrastructure-design.md`).

## Files

Main code, `src/main/java/com/travelassistant/knowledge/` (26 files): `DocumentCursor`, `DocumentPage`, `DocumentReader`, `DocumentService`, `DocumentSummary`, `JdbcKnowledgeDocumentStore`, `KnowledgeAdminController`, `KnowledgeCollection`, `KnowledgeConfiguration`, `KnowledgeDocument`, `KnowledgeDocumentStore`, `KnowledgeEmbedder`, `KnowledgeErrors`, `KnowledgeExceptionHandler`, `KnowledgeMatch`, `KnowledgeMetrics`, `KnowledgeProperties`, `KnowledgeRetrieval`, `KnowledgeRetrievalService`, `KnowledgeSearchRequest`, `KnowledgeSearchResponse`, `KnowledgeStartupCheck`, `KnowledgeVectorStore`, `QdrantVectorStore`, `TextChunker`, `VectorStoreException`.

Other main files: `src/main/resources/db/migration/V2__knowledge.sql` (new), `src/main/resources/application.yml` (multipart limits and `app.knowledge`), `src/main/resources/static/index.html` and `app.js` (Screen 4).

Tests: `src/test/java/com/travelassistant/knowledge/` (12 test and support files: `TextChunkerTest`, `DocumentReaderTest`, `DocumentServiceTest`, `KnowledgeRetrievalServiceTest`, `KnowledgeAdminControllerTest`, `QdrantVectorStoreTest`, `KnowledgeStartupCheckTest`, `KnowledgePropertiesTest`, `KnowledgePageTest`, plus `KnowledgeFakes`, `KnowledgeRig`, `QdrantStub`); `src/test/java/com/travelassistant/integration/KnowledgeFlowIT.java` and `KnowledgeEmbeddingStub.java`; `src/test/resources/application-test.yml` (startup check off for the other tests).

Deployment: `deploy/helm/travel-assistant/values.yaml`, `templates/configmap.yaml`, `templates/_helpers.tpl`, `templates/networkpolicy.yaml`; CI: `.github/workflows/ci.yml`.

Full list with paths: `code-generation/source-manifest.json`.

## Review findings addressed (code-generation review R-01 to R-05)

- **R-01 (replace connection-pool occupancy):** `DocumentService.replace` now does a non-locking existence/revision read (`store.currentHeads`) before embedding, embeds and stages vectors outside any database transaction, and holds the `FOR UPDATE` row lock only for the short revision update. A concurrent change since the first read is refused with 409 `CONCURRENT_UPDATE` and compensation deletes only this attempt's staged revision (`KnowledgeVectorStore.deleteRevision`), never the concurrent winner's or previous revision's vectors. Post-commit cleanup also calls `deleteRevision` for the exact superseded `previousRevision` only (never `deleteOtherRevisions`), so a delayed cleanup from an earlier replace cannot delete a later committed revision's live vectors.
- **R-02 (BOM-only files):** `DocumentReader.read` strips the leading `\uFEFF` before the blank check; `chunksOf` also refuses empty chunk lists. BOM-only and BOM-plus-whitespace `.txt` files now return 400 `VALIDATION_FAILED` (field `file`) per BR4.3 instead of 503 `DATABASE_UNAVAILABLE`. Unit tests added in `DocumentReaderTest` and `DocumentServiceTest`.
- **R-03 (unit-test command scoping):** `unit-test-instructions.md` scopes the integration command with `-Dtest=NONE` and labels `./mvnw -B verify` as the once-per-project Build and Test full-suite coverage check.
- **R-04 (contract error codes and metadata):** `contract-summary.md` error table now includes `EMBEDDING_UNAVAILABLE` (503), `VECTOR_STORE_UNAVAILABLE` (503), and `CONCURRENT_UPDATE` (409). This summary reflects engine-routed review and the 26 main knowledge files.
- **R-05 (plan-to-code naming note):** Plan Steps 3 and 9 used shorthand column and route wording. The implemented table columns (matching migration `V2__knowledge.sql` and `JdbcKnowledgeDocumentStore`) are `(document_id, title, author, source_type, loaded_by_user_id, loaded_at, revision_id, chunk_count, collection_name)`, and the implemented C4 REST paths are `PUT /api/v1/kb/documents/{documentId}`, `DELETE /api/v1/kb/documents/{documentId}`, and `GET /api/v1/kb/documents` (not `/api/v1/kb/{id}` or `GET /api/v1/kb`).

## Results

| Check | Result |
|---|---|
| Unit tests, knowledge package | 93 tests, all pass |
| Unit tests, whole build | 344 tests, all pass |
| Integration tests, knowledge | 7 tests, all pass (real Postgres 15 and Qdrant 1.15.1) |
| Integration tests, whole build | 28 tests, all pass |
| Spotless and Checkstyle | Clean (0 Checkstyle violations) |
| JaCoCo gate 0.80 | Met |
| Coverage, bundle | 94.57% line, 95.41% instruction |
| Coverage, knowledge package | 94.62% line (528 of 558 lines), 95.16% instruction |
| Helm lint and template | Clean for profile dev and prod, Qdrant on and off, embedding openai and voyage |

Baseline before U4: `./mvnw -B verify` was BUILD SUCCESS with 21 integration tests.

## Decisions (each one listed)

| ID | Decision | Status |
|---|---|---|
| D-U4-1 | Document formats: `.txt` and `.md` only, UTF-8. PDF and Word are refused with 400 `VALIDATION_FAILED` (field `file`). | Stated default, not confirmed. Open for the team. |
| D-U4-2 | Document size: 1,048,576 bytes (1 MiB). Servlet limit 2 MB so the service gives the refusal. | Stated default, not confirmed. |
| D-U4-3 | Chunking: 1,000 characters, 150 overlap, break at the last whitespace within the final 100 characters, blank chunks dropped. FR3.2 leaves these open. | Stated default, not confirmed. |
| D-U4-4 | Top k: default 5, range 1 to 20. Plan top k: 5. | Stated default, not confirmed. |
| D-U4-5 | Query text: at most 1,000 characters. | Stated default, not confirmed. |
| D-U4-6 | Startup: creates the collection when absent; refuses to start on a dimension mismatch or when Qdrant is unreachable. | Stated default, not confirmed. |
| D-U4-7 | Document list: page size default 20, range 1 to 100; keyset cursor on `(loaded_at, document_id)`. | Stated default, not confirmed. |
| D-U4-8 | Excerpt: first 300 characters of a chunk. | Stated default, not confirmed. |
| D-U4-9 | Retention: documents are kept until an Administrator deletes them; no purge operation. | Stated; follows FR7.1 (plans and conversations only). |
| D-U4-10 | Role check runs before any file is read (U2 runs validation first; U4 differs because the body is the expensive part). | Stated; differs from U2's D6. Record it. |
| D-U4-11 | Physical collection name: `knowledge_custom__<provider>__<model>__<dim>` (for example `knowledge_custom__openai__text_embedding_3_small__1536`), built by `EmbeddingCollections.collectionName`. FR3.2 names the bare `knowledge_custom`. | Departs from FR3.2 because CR2.2 requires the provider, model and dimension in the name. Record it. |
| D-U4-12 | Qdrant is reached through its REST API with the JDK `HttpClient`; no new dependency. | Stated. |
| D-U4-13 | Rule IDs use the `BR4.x` prefix, not a continuation of BR1.x (the plan suggested BR1.33). | Stated. |
| D-U4-14 | Source type values on Screen 4: text, guide, itinerary, other, or not set. The server accepts any string up to 64 characters. | Proposed default, not confirmed. |
| D-U4-15 | New error codes (additive): `EMBEDDING_UNAVAILABLE` (503, for every embedding error) and `VECTOR_STORE_UNAVAILABLE` (503). Existing codes unchanged. | Stated; contract needs the entry. |
| D-U4-16 | Document text is kept only in the Qdrant payload (`text`); the original file is not kept. The catalogue holds metadata only. | Stated. |
| D-U4-17 | Write ordering: vectors first, then the catalogue row; replace locks the row and removes the old revision after commit; delete removes vectors then the row. | Stated; see BR4.8, BR4.10, BR4.12. |
| D-U4-18 | Retrieval filters stale hits, so a search can return fewer than top k. | Stated. |
| D-U4-19 | Embedding dimension: 1,536 (FR3.2 and A-2). The specification file's section 6 says 384 dimensions and batch size 1000. The requirements win; the conflict is recorded here and should be corrected in the specification. | Requirements win; spec to correct. |
| D-U4-20 | Open item 13 (re-embedding an existing collection when the default changes) stays open for U4. U4 refuses start on a mismatch instead of re-embedding. | Still open. |

## Undecided values (one by one)

1. Accepted document formats beyond `.txt` and `.md` (PDF, Word): not decided.
2. Document size limit (1 MiB stated).
3. Chunk size (1,000 stated) and overlap (150 stated).
4. Chunk break rule (last whitespace within the final 100 characters stated).
5. Default top k (5 stated) and maximum top k (20 stated).
6. Plan top k (5 stated).
7. Query length limit (1,000 stated).
8. Excerpt length (300 stated).
9. List page size default (20) and maximum (100).
10. Source type values on Screen 4 (text, guide, itinerary, other stated).
11. Whether a changed default provider or model re-embeds an existing collection (open item 13).
12. Whether startup refusal on an unreachable Qdrant is the desired behaviour in every environment (stated: refuse).
13. Whether an external Qdrant needs a key in the chart (not set; the key is optional through the environment).
14. Probe path under the Qdrant NetworkPolicy on the real CNI (review R-08).

## Not verified

- Live embedding calls to OpenAI or Voyage (only the local stub was used).
- Latency targets NFR2, NFR5, NFR6 under load; memory target NFR11.
- Export of the new metrics through the OpenTelemetry collector end to end.
- A live Helm install.
- Screen 4 in a browser (the static page tests check the markup and script rules only).
