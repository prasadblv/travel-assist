# Business Rules: U4 Knowledge

> Unit: `u4-knowledge` (Bolt B4). **Built by hand, outside the AI-DLC engine**, on 2026-12-25. The engine did not route this unit; no engine state was changed.
> The fenced `yaml` block is the source of truth for the U4 rules. Rule IDs are `BR4.x` (the IDs used in the code comments). The plan's suggestion to continue the BR1 sequence was not followed: the code and tests already use `BR4.x`, so the prefix follows the unit (recorded as a decision in `code-generation/code-summary.md`). U1 and U2 rules still apply where they touch the knowledge endpoints: BR1.4 (token checks), BR1.31 (view at `/chat`).

```yaml
rules:
  - id: BR4.1
    statement: Every knowledge operation needs the Administrator role. A Traveller gets 403 ROLE_REQUIRED and nothing else happens.
    category: authorization
    applies_to: load, list, replace, delete, administrator test query (C4)
    trigger: a signed-in caller uses a knowledge endpoint
    logic: IF the caller's role is not ADMINISTRATOR THEN respond 403 ROLE_REQUIRED. The check runs before any file is read, any embedding call is made, and any row is touched. Missing token gives 401 (U1 filter, BR1.4).
    violation: 403 ROLE_REQUIRED
    source: US4.1, US4.2, US4.3, contract C6, AdministratorCheck (U2)
  - id: BR4.2
    statement: Only .txt and .md documents are accepted. Any other file is refused and the file field is named.
    category: validation
    applies_to: load and replace (multipart field file)
    trigger: a file is submitted
    logic: IF the file name is missing, or does not end in .txt or .md (any letter case) THEN 400 VALIDATION_FAILED with field "file". PDF and Word files are refused in this unit.
    violation: 400 VALIDATION_FAILED; field file
    source: US4.1, decision D-U4-1 (formats)
  - id: BR4.3
    statement: A document is at most 1,048,576 bytes and must be UTF-8 text with some content. Anything else is refused and the file field is named.
    category: validation
    applies_to: load and replace
    trigger: a file is read
    logic: IF the size is over 1,048,576 bytes THEN 400 VALIDATION_FAILED (field file, "larger than the upload limit"). IF the bytes are not valid UTF-8 THEN 400 VALIDATION_FAILED (field file). A leading byte-order mark is removed first, and IF the remaining text is empty or only whitespace THEN 400 VALIDATION_FAILED (field file). The servlet limit is 2 MB, so the service, not the container, gives this refusal.
    violation: 400 VALIDATION_FAILED; field file
    source: US4.1, decision D-U4-2 (size)
  - id: BR4.4
    statement: A load is all or nothing. A refused or failed load leaves no visible document and no vectors.
    category: consistency
    applies_to: load
    trigger: any step of a load fails
    logic: Order: checks, embed, write vectors, insert row. IF embedding fails THEN nothing is written. IF the vector write fails THEN nothing is written. IF the row insert fails THEN the vectors written are removed and the database error is raised. No row exists without its vectors.
    violation: none (the refusal is reported; nothing is left behind)
    source: AC4.1.3, BR4.8, BR4.16
  - id: BR4.5
    statement: A title is required (1 to 200 characters). An author (up to 200 characters) and a source type (up to 64 characters) are optional; a blank value is stored as no value.
    category: validation
    applies_to: load and replace metadata
    trigger: metadata is submitted
    logic: IF title is blank after trimming, or longer than 200 THEN 400 VALIDATION_FAILED (field title). IF author is longer than 200 THEN 400 (field author). IF sourceType is longer than 64 THEN 400 (field sourceType). Source type values in the screen are text, guide, itinerary, other, or not set (proposed default, see decisions).
    violation: 400 VALIDATION_FAILED; field named
    source: AC4.1.1, FR3.1
  - id: BR4.6
    statement: Every embedding call names its input type. Stored chunks are embedded as DOCUMENT; questions (test queries and plan queries) as QUERY. The knowledge base never calls the provider without one.
    category: data
    applies_to: KnowledgeEmbedder (uses the shared embedding client)
    trigger: a load, replace, test query, or plan retrieval embeds text
    logic: load and replace call embed(chunks, DOCUMENT); test query and plan retrieval call embed([query], QUERY). Voyage sends input_type; OpenAI ignores it.
    violation: none reachable (the type is a required argument)
    source: CR3, requirements NFR and CR3 (embedding input type), BR1.17, BR1.18 (shared)
  - id: BR4.7
    statement: A document is split into chunks of at most 1,000 characters, consecutive chunks share 150 characters, and a chunk ends at a word boundary when one is within the last 100 characters. Blank chunks are dropped.
    category: data
    applies_to: TextChunker
    trigger: a document is loaded or replaced
    logic: window = 1,000 characters; step = window - 150; the cut moves back to the last whitespace inside the final 100 characters of the window when one exists; a text without spaces is cut at the window end; every chunk is trimmed; chunks that are empty after trimming are dropped; chunkIndex is the position among the kept chunks.
    violation: none (a deterministic split)
    source: decision D-U4-3 (chunking values, FR3.2 leaves them open)
  - id: BR4.8
    statement: Vectors are written before the catalogue row. A failed write removes what was written, so the catalogue never points at missing vectors and the vectors never outlive a refused load.
    category: consistency
    applies_to: DocumentService.load, replace
    trigger: the vector write or the row write fails
    logic: load: vector write failure gives 503 VECTOR_STORE_UNAVAILABLE and removes nothing else (none written); row insert failure removes the document's vectors (best effort) and re-raises. Cleanup failures are logged, not raised.
    violation: 503 VECTOR_STORE_UNAVAILABLE when the write fails
    source: AC4.1.3, NFR6 (no partial state)
  - id: BR4.9
    statement: At startup the knowledge collection is created when absent. A stored collection of another dimension, or an unreachable Qdrant, stops the application from starting.
    category: constraint
    applies_to: KnowledgeStartupCheck (ApplicationRunner); collection name from KnowledgeCollection
    trigger: application start with app.knowledge.startup-check = true
    logic: IF the collection is absent THEN create it with the configured dimension (1,536 for the default model). IF present and the stored size differs THEN refuse to start (EmbeddingCollections.requireStoredDimension). IF Qdrant cannot be reached THEN refuse to start with a message naming app.knowledge.qdrant.url. The check is off only where the setting says so (the shared test profile).
    violation: application does not start; no silent partial start
    source: CR2.2, decision D-U4-6 (refuse start), open item 13 (re-embedding still open)
  - id: BR4.10
    statement: A replace keeps the document id. The new content gets a new revision. The previous revision's vectors are removed only after the new revision is committed.
    category: consistency
    applies_to: DocumentService.replace
    trigger: an administrator replaces a document
    logic: read the current revision non-locking (unknown id gives 404 first, BR4.12); embed the new chunks as DOCUMENT and stage the new vectors under a new revisionId outside any database transaction; then in a short transaction lock the row, verify the revision is still expected, and update the row (409 CONCURRENT_UPDATE if changed); commit; then remove the vectors whose revision is not the new one. A failure before commit removes the staged new vectors and keeps the previous revision as it was.
    violation: 404 NOT_FOUND (unknown id); 409 CONCURRENT_UPDATE (concurrent edit); 503 VECTOR_STORE_UNAVAILABLE (previous revision kept)
    source: AC4.3.1, FR3.4
  - id: BR4.11
    statement: Retrieval returns only chunks whose revision is the document's current revision. Stale vectors and vectors of deleted documents never reach a reader.
    category: data
    applies_to: KnowledgeRetrievalService (administrator test and plan retrieval)
    trigger: a search returns hits
    logic: join the hits to the catalogue by documentId; keep a hit only when the catalogue exists and its revisionId equals the hit's revisionId. The title shown is the catalogue's current title. A search can return fewer than topK matches when stale vectors are filtered out.
    violation: none (the stale hit is dropped)
    source: AC4.3.1, AC4.3.2, FR3.3
  - id: BR4.12
    statement: An unknown document id is refused as not found before any embedding call. A delete removes the vectors before the row, so a document stops appearing in retrieval before it disappears from the catalogue.
    category: validation
    applies_to: replace, delete
    trigger: a document id in the path is not a known document
    logic: parse the id (an id that is not a UUID is treated as unknown). replace: read the current revision non-locking; IF no row THEN 404 NOT_FOUND before embedding; row lock is taken only for the short final update. delete: lock the row, IF no row THEN 404 NOT_FOUND; remove the document's vectors first; IF vector removal fails THEN 503 and the row stays. If a later DB row delete/commit fails after vectors were removed, the row remains without vectors (retrieval returns no hits for it) and a retry of delete finishes removal.
    violation: 404 NOT_FOUND; 503 VECTOR_STORE_UNAVAILABLE when vector removal fails
    source: AC4.3.2, contract error table (NOT_FOUND)
  - id: BR4.13
    statement: The administrator test takes a query of 1 to 1,000 characters and a top k of 1 to 20; the default top k is 5.
    category: validation
    applies_to: POST /api/v1/kb/retrieve
    trigger: a test query is submitted
    logic: IF query is blank THEN 400 VALIDATION_FAILED (field query). IF query is longer than 1,000 characters THEN 400 VALIDATION_FAILED (field query). IF topK is absent THEN 5. IF topK is below 1 or above 20 THEN 400 TOP_K_OUT_OF_RANGE (field topK, detail names the maximum).
    violation: 400 VALIDATION_FAILED or TOP_K_OUT_OF_RANGE
    source: US4.2, AC4.2.1, AC4.2.2, decision D-U4-4 (top k), D-U4-5 (query length)
  - id: BR4.14
    statement: The document list is newest first, one page at a time. The page size is 1 to 100 (default 20). The cursor is opaque and encodes the last row shown; a cursor that cannot be read is refused.
    category: data
    applies_to: GET /api/v1/kb/documents; DocumentCursor
    trigger: the list is requested
    logic: order by loadedAt descending, then documentId descending; fetch one row more than the page size to know whether a next page exists; the cursor is URL-safe Base64 (no padding) of "loadedAt|documentId". IF limit is outside 1 to 100 THEN 400 VALIDATION_FAILED (field limit). IF the cursor does not decode THEN 400 INVALID_CURSOR.
    violation: 400 VALIDATION_FAILED (limit); 400 INVALID_CURSOR
    source: decision D-U4-7 (paging values), contract DocumentPage
  - id: BR4.15
    statement: A match shows only the start of its chunk, at most 300 characters.
    category: data
    applies_to: KnowledgeRetrievalService.excerpt
    trigger: a match is returned
    logic: excerpt = first 300 characters of the stripped chunk text. The full chunk is not returned to the administrator screen.
    violation: none
    source: decision D-U4-8 (excerpt length)
  - id: BR4.16
    statement: When the embedding service or the vector index does not answer, the operation is refused with a 503 code and nothing is saved or removed.
    category: integration
    applies_to: load, replace, delete, retrieval
    trigger: a call to the embedding provider or to Qdrant fails
    logic: any embedding error gives 503 EMBEDDING_UNAVAILABLE and counts travel-agent.embedding.error with the provider code as tag. Any vector index error gives 503 VECTOR_STORE_UNAVAILABLE. The error text sent to the caller is the fixed refusal, never the provider's body.
    violation: 503 EMBEDDING_UNAVAILABLE or VECTOR_STORE_UNAVAILABLE
    source: NFR3 (degrade with a clear message), NFR14, contract error table (new codes, additive)
  - id: BR4.17
    statement: Planning gets the plan top k (5) of current matches. The query text is the destination and the request text, joined by a colon, when a destination is given.
    category: data
    applies_to: KnowledgeRetrieval.retrieveForPlan (internal, no endpoint)
    trigger: Planning asks for knowledge for a plan request
    logic: IF destination is blank THEN query = request text ELSE query = destination + ": " + request text. The request text is checked as in BR4.13 (not blank, at most 1,000 characters). Embedded as QUERY. An empty result is a normal answer (AC2.2.2), not an error.
    violation: 400 VALIDATION_FAILED (field query) when the request text is blank
    source: US2.2, C7, FR2.2, decision D-U4-4 (plan top k)
  - id: BR4.18
    statement: Documents have no purge. They stay until an Administrator deletes them. No purge operation is registered for U4.
    category: retention
    applies_to: daily purge scheduler (U1)
    trigger: the daily purge runs
    logic: U4 does not register a PurgeOperation. The catalogue and the Qdrant collection are not pruned by time.
    violation: none
    source: FR7.1 (plans and conversations only), decision D-U4-9 (retention)
  - id: BR4.19
    statement: The Administrator role is checked before the file is read, not after. This differs from U2's order (validation first), because for the knowledge endpoints the body is the expensive part.
    category: authorization
    applies_to: load, replace
    trigger: a load or replace request arrives from a non-administrator
    logic: AdministratorCheck runs first; the optional request parameters are read as optional so that a missing file is reported after the role check, never before it.
    violation: 403 ROLE_REQUIRED even when the file is also missing
    source: decision D-U4-10 (check order), BR4.1
```

## Decision notes

The decisions D-U4-1 to D-U4-10 are listed one by one, with their status, in `code-generation/code-summary.md`. Each rule above names the decision it depends on.
