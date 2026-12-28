# Entities: U4 Knowledge

> Unit: `u4-knowledge` (Bolt B4). Built from `unit-of-work.md` (U4 scope), `requirements.md` (FR3, FR7), and `components.md` (Knowledge component ownership). Owners name the unit that writes the entity; other units only read it through the interface named.

## knowledge_document (catalogue row)

Owner: U4. Migration `V2__knowledge.sql`. Index `knowledge_document_loaded_at_idx` on `(loaded_at DESC, document_id DESC)` for the list.

| Field | Type | Rule |
|---|---|---|
| document_id | UUID, primary key | Created on load; never changes (BR4.10) |
| title | varchar(200), not null | BR4.5 |
| author | varchar(200), nullable | BR4.5 |
| source_type | varchar(64), nullable | BR4.5 |
| loaded_by_user_id | UUID, not null, references `app_user(user_id)` | The Administrator who loaded or last replaced it |
| loaded_at | timestamptz, not null | Set on load and on replace (the list order) |
| revision_id | UUID, not null | New on every load and replace (BR4.10, BR4.11) |
| chunk_count | integer, not null | Chunks in the current revision |
| collection_name | varchar, not null | Physical Qdrant collection (BR1.17 naming) |

No text is stored here. The original file is not kept.

## Chunk vector (Qdrant point)

Owner: U4. Collection `knowledge_custom__<provider>__<model>__<dim>` (for example `knowledge_custom__openai__text_embedding_3_small__1536`), created by `EmbeddingCollections.collectionName`.

| Payload field | Meaning |
|---|---|
| documentId | The catalogue row (indexed as keyword, used to delete a document) |
| revisionId | The revision the chunk belongs to (BR4.11) |
| chunkIndex | Position in the document |
| text | The chunk text (the only place the text is kept; read for excerpts) |

Vector: 1,536 floats (default model), cosine distance.

## DocumentSummary (read model, DTO)

Owner: U4. Fields: `documentId`, `title`, `author`, `sourceType`, `loadedAt`. Never carries text or vectors.

## DocumentPage (read model)

Owner: U4. Fields: `items` (DocumentSummary list, newest first), `nextCursor` (null on the last page).

## KnowledgeMatch (read model, also the C7 result for Planning)

Owner: U4. Fields: `documentId`, `title` (current), `excerpt` (300 characters at most), `score`.

## KnowledgeSearchRequest and KnowledgeSearchResponse (DTOs)

Owner: U4. Request: `query`, optional `topK`. Response: `matches`.

## Not owned here

- The app user (`app_user`) and the Caller: U2 (read through `AdministratorCheck` and `CurrentCaller`).
- The embedding client and its settings: shared `com.travelassistant.embedding` (reused, not copied).
- The plan that consumes matches: U3.
