# Functional Design Questions: U4 Knowledge

These questions shape the knowledge unit: document load/replace/delete, test retrieval, and internal retrieval for planning. Pick one letter per question.

## Q1. Are PDF and Word files supported?

A. No — only `.txt` and `.md` files are accepted (Recommended; formats out of scope for U4)
B. Yes — PDF and Word are also accepted
X. Other (please specify)

[Answer]: A

## Q2. Does U4 register a PurgeOperation with U1's scheduler?

A. No — documents have no purge; they stay until an Administrator deletes them (Recommended; FR7.1 covers plans and conversations only)
B. Yes — documents are purged after 30 days like plans and conversations
X. Other (please specify)

[Answer]: A

## Q3. Does the embedding provider default to OpenAI or Voyage?

A. OpenAI (`text-embedding-3-small`, 1,536 dimensions) (Recommended; matches FR3.2 and A-2)
B. Voyage (`voyage-4`, 1,024 dimensions)
X. Other (please specify)

[Answer]: A

## Q4. Is the Qdrant collection name fixed as `knowledge_custom`, or does it include provider/model/dimension?

A. `knowledge_custom` as named in FR3.2; collection rebuilt if provider/model changes (Recommended)
B. `knowledge_custom__<provider>__<model>__<dim>` (matches EmbeddingCollections naming)
X. Other (please specify)

[Answer]: A
