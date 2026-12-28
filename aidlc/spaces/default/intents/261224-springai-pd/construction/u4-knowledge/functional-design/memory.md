<!-- INVARIANT: examples are single-line HTML comments so a fresh template parses to total=0 (MEMORY_EMPTY). Do NOT un-comment or split across lines. t100 guards this. -->
> This file is kept up to date automatically while the stage runs.

## Interpretations
2026-12-28 — U4 owns KnowledgeDocument entities and Qdrant vectors in knowledge_custom. Embedding provider is OpenAI (text-embedding-3-small, 1,536 dimensions) per FR3.2. Collection rebuilt if provider/model changes (CR2.2).

## Deviations
2026-12-28 — Rule IDs use BR4.x prefix (matching code/tests already written) rather than continuing from BR1.33. Recorded as a decision in code-generation/code-summary.md.

## Tradeoffs
2026-12-28 — Documents have no purge (BR4.18); they stay until an Administrator deletes them. FR7.1 covers plans and conversations only.

## Open questions
None.
