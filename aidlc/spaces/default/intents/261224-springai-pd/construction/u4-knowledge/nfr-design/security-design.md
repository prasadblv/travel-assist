# Security Design: U4 Knowledge

> Unit: `u4-knowledge` (Bolt B4). Design for NFR15.1 to NFR15.5 from `security-requirements.md`.

Sources: `security-requirements`, `tech-stack-decisions`, `functional-spec`.

| Concern | Pattern | Implementation |
|---|---|---|
| Authentication & authorization | Every knowledge endpoint requires a valid JWT and Administrator role; role check runs before any file is read | `AdministratorCheck`, Spring Security config (BR4.1, BR4.19) |
| Secrets management | Qdrant API key optional via `QDRANT_API_KEY`, sent only as `api-key` HTTP header, redacted in `toString`. Embedding key from environment (`OPENAI_API_KEY` or `VOYAGE_API_KEY` per CR3.1), never logged | `KnowledgeProperties`, `QdrantVectorStore`, shared embedding client |
| Input validation | Only `.txt` and `.md` accepted; UTF-8 text extracted; size limit enforced in service (1 MiB) after servlet multipart cap (2 MB) | `DocumentReader`, `KnowledgeExceptionHandler` |
| Output encoding | Extracted text rendered as plain text in UI, never as HTML; CSP forbids inline script/style | `index.html`, `app.js` |
| Network isolation | NetworkPolicy restricts Qdrant access to application pods when `networkPolicy.enabled` and `qdrant.enabled` are true. When NetworkPolicy is disabled or external Qdrant is used, `QDRANT_API_KEY` should be set unless risk-accepted | Helm `networkpolicy.yaml` |
