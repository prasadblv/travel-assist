# Functional Specification: U4 Knowledge

> Unit: `u4-knowledge` (Bolt B4). **Built by hand, outside the AI-DLC engine.** The engine did not route this unit and no engine state was changed. Source of truth for the rules: `rules.md` in this folder.

## Purpose

The knowledge base holds the administrator's own travel documents (`.txt` and `.md`). Administrators load, replace, list and delete them. Each document is split into chunks, each chunk is embedded, and the vectors are stored in Qdrant. Two readers use the vectors:

- **Administrator test** (Screen 4, US4.2): an Administrator types a query and sees the matching chunks, with score, title and a short excerpt.
- **Planning** (US2.2, contract C7): Planning asks for the knowledge that matches a plan request. This is an internal call, not an endpoint.

## Scope

In scope (U4 owns these):

| Area | Stories and criteria |
|---|---|
| Load a document | US4.1; AC4.1.1 to AC4.1.3 |
| Test retrieval with top k | US4.2; AC4.2.1, AC4.2.2 |
| Replace and delete, list | US4.3; AC4.3.1, AC4.3.2 |
| Internal retrieval for Planning | US2.2 |
| Knowledge base screen (Screen 4) | US6.3 |

Out of scope: PDF and Word files (not supported in this unit, see decisions), the plan itself (U3), online sources (U5), and the embedding provider choice (shared, `com.travelassistant.embedding`, reused and not copied).

## Endpoints (contract C4)

All endpoints need a token (401 without one) and the Administrator role (403 `ROLE_REQUIRED`, checked before any file is read or embedded, BR4.1).

| Method and path | Purpose | Success | Refusals |
|---|---|---|---|
| `POST /api/v1/kb/load` (multipart: `file`, `title`, optional `author`, `sourceType`) | Load a document | 201 DocumentSummary | 400 VALIDATION_FAILED (field `file`, `title`, `author`, `sourceType`); 403; 503 EMBEDDING_UNAVAILABLE or VECTOR_STORE_UNAVAILABLE (nothing saved) |
| `GET /api/v1/kb/documents?limit=&cursor=` | List documents, newest first | 200 DocumentPage | 400 VALIDATION_FAILED (`limit`); 400 INVALID_CURSOR; 403 |
| `PUT /api/v1/kb/documents/{documentId}` (multipart) | Replace content and metadata; id kept | 200 DocumentSummary | 400; 403; 404 NOT_FOUND; 409 CONCURRENT_UPDATE; 503 (nothing changed) |
| `DELETE /api/v1/kb/documents/{documentId}` | Delete the document and its vectors | 204 | 403; 404 NOT_FOUND; 503 (nothing removed) |
| `POST /api/v1/kb/retrieve` (JSON `query`, optional `topK`) | Administrator test query | 200 KnowledgeSearchResponse | 400 VALIDATION_FAILED (`query`); 400 TOP_K_OUT_OF_RANGE (`topK`); 403; 503 |

Internal (no endpoint): `KnowledgeRetrieval.retrieveForPlan(query, destination)` for Planning (C7). It returns the same match shape, with the plan top k.

## Flows

### Load (US4.1)
1. Administrator check (BR4.1). A Traveller gets 403 and nothing else happens.
2. Metadata check: title required (1 to 200 characters); author and source type optional, length limited (BR4.5).
3. File check: name ends in `.txt` or `.md`, at most 1,048,576 bytes, UTF-8 text, not empty (BR4.2, BR4.3). The file is read once; the original file is not kept.
4. Split into chunks of 1,000 characters with 150 overlap (BR4.7).
5. Embed every chunk as a `DOCUMENT` (BR4.6). A provider failure gives 503 EMBEDDING_UNAVAILABLE and saves nothing (BR4.16).
6. Write the vectors to Qdrant (points carry `documentId`, `revisionId`, `chunkIndex`, `text`). A failure gives 503 VECTOR_STORE_UNAVAILABLE and removes what was written (BR4.8).
7. Insert the catalogue row. If that fails, the vectors are removed and the error is raised (BR4.8).
8. Return 201 with the summary.

### Replace (US4.3, AC4.3.1)
1. Administrator check, then metadata and file checks (same as load).
2. Read the current revision non-locking. An unknown id gives 404 before any embedding call (BR4.12).
3. Embed the new chunks as `DOCUMENT` and write them under a new `revisionId` outside any database transaction, then in a short transaction lock the row, verify the expected revision (else 409 `CONCURRENT_UPDATE`), and update the row (BR4.10).
4. After the commit, remove the vectors of the previous revision. A failure here is logged; the old vectors stay invisible because retrieval only returns the current revision (BR4.11).
5. The document id does not change.

### Delete (US4.3, AC4.3.2)
1. Administrator check; lock the row; unknown id gives 404.
2. Remove the document's vectors from Qdrant first, so it stops appearing in retrieval (BR4.12).
3. Delete the row in the same transaction. If the vector removal fails, nothing is removed and 503 is returned. If a database failure occurs after vectors were already removed, the transaction rolls back leaving the row without vectors (retrieval returns no hits for it); re-running delete completes removal.

### List (BR4.14)
- Newest first by `loadedAt`, then by id. Page size default 20, range 1 to 100.
- The next cursor is an opaque value. A cursor that cannot be read is 400 INVALID_CURSOR.

### Administrator test (US4.2, AC4.2.1, AC4.2.2)
1. Administrator check (BR4.1). `topK` default 5; outside 1 to 20 gives 400 TOP_K_OUT_OF_RANGE (BR4.13).
2. Query checked: not blank, at most 1,000 characters (BR4.13).
3. Embed the query as a `QUERY` (BR4.6). Search Qdrant for `topK` nearest chunks.
4. Keep only hits whose revision is the document's current revision (BR4.11). The result can be shorter than `topK` in that case.
5. Return matches highest score first. Each match has the document id, the current title, an excerpt of 300 characters (BR4.15), and the score. An empty list is a normal answer (no matching knowledge).

### Retrieval for Planning (US2.2, C7)
- Same search as the administrator test, with the plan top k (5) and no role check (Planning has checked the caller).
- Query text: `destination + ": " + query` when a destination is set, else the query alone (BR4.17).

### Startup (BR4.9)
- The knowledge collection is created when absent, or checked against the configured dimension. A mismatch or an unreachable Qdrant stops the application from starting. Switched off in the shared test profile, on in the knowledge integration test.

## Screen 4: Knowledge base (US6.3)

A view inside `/chat`, like the Account view (BR1.31 pattern). No new public route.
- Button "Knowledge base" in the chat header, shown only to Administrators (the page reads the role from `GET /api/v1/account`; the server checks again).
- Load form (file input `.txt,.md`, title, author, source type).
- Document list with Replace and Delete per row, "Show more" for the next page.
- Replace panel (opens from a row), Delete confirmation in a dialog.
- Test query form: query text and top k select 1 to 20 (default 5), results listed with title, score and excerpt.
- All text rendered with `textContent`; no inline script.

## Failure behaviour

| Failure | Behaviour |
|---|---|
| Embedding provider down or rejects the call | 503 EMBEDDING_UNAVAILABLE; nothing saved; metric `travel-agent.embedding.error` counted by code |
| Qdrant down during load, replace or delete | 503 VECTOR_STORE_UNAVAILABLE; nothing saved or removed |
| Database down during load | The vectors written are removed; the database error is raised |
| Database down during replace or delete | Transaction rolls back; the previous revision remains current |
| Qdrant down during retrieval | 503 VECTOR_STORE_UNAVAILABLE |
| Stale vectors left after a failed cleanup | Invisible to retrieval (BR4.11) |
| Qdrant unreachable at startup | Application refuses to start (BR4.9) |

## Metrics

- `travel-agent.rag.search.duration` (Timer): duration of one retrieval.
- `travel-agent.embedding.error` (Counter, tag `code`): failed embedding calls.
- `travel-agent.vector.search.ratio` (Gauge): share of searches that found at least one current match.

## Retention

Documents have no purge. They stay until an Administrator deletes them. U4 registers no `PurgeOperation` (FR7.1 covers plans and conversations only).
