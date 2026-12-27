# Risk and Sequencing Rationale: Spring AI Travel Assistant

> Stage: Delivery Planning. A **walking skeleton** is the first Bolt, the smallest slice that runs end to end. Q1 chose a thin end-to-end slice first, then the riskiest parts, then the rest.

## Why this order

1. **Walking skeleton first (B1, U1).** The team practice is to build a thin end-to-end slice first to prove the pieces connect. Sign-in and a chat reply touch the token code, the chat path, and the module wiring, which every later Bolt uses.
2. **Identity next (B2, U2).** Knowledge (B4) checks the Administrator role through Identity (contract C6), so Identity must exist first.
3. **External information (B3, U5).** The three online sources carry the most external risk (OQ-2 on Booking.com, provider keys, rate limits). Settling them early (Q5 A and Q6 A) tests the risk before the planning flow depends on it. B3 has no dependency, so it can run alongside B2 if parallel mode is enabled.
4. **Knowledge (B4, U4).** The vector store and the embedding model (1,536 dimensions) are the second external risk. Internal retrieval is needed by planning (contract C7).
5. **Planning last (B5, U3).** It depends on every other unit, and it carries the most user-visible behaviour, so it is built once its parts are proven.

## Risks and how the order handles them

| Risk | Where it is tested | Mitigation |
|---|---|---|
| External services (OpenAI, Qdrant, the three sources) fail to connect | B1 (OpenAI chat), B3 (sources), B4 (Qdrant, embeddings) | Each Bolt proves its own connection before planning depends on it |
| Booking.com rate limits and cost (OQ-2) | B3 | Settled before the hotel adapter is built (Q5 A) |
| Availability and reviews source (US3.4) unknown | B5 | "none found" until confirmed; the story is still buildable |
| Owner-only access (NFR15) | B5 (and B2 for accounts) | Owner check on every plan route, tested in B5; row-level security in PostgreSQL |
| Plan latency (NFR1, 2 seconds P95) | B5 | Measured in B5 with the B3 and B4 calls in place |

## Confidence

Each Bolt names a confidence hypothesis in `bolt-plan.md`. A failed hypothesis sends the work back to the owning Bolt's design, before any later Bolt builds on it.

## Method

No formal score was used (Q2 A). The order follows the dependency graph in `unit-of-work-dependency.md`, the walking-skeleton-first practice, and the external risk of each unit.
