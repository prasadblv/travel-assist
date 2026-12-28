# Scalability Requirements: U3 Planning

> Unit: `u3-planning` (Bolt B3). Derived targets from `requirements.md` NFR8, NFR9.

| ID | Requirement | Target | Source | Status | Evidence |
|---|---|---|---|---|---|
| NFR8.1 | 1,000 concurrent users | 1,000 concurrent users target (stateless reads); LLM-backed writes bounded by provider capacity | NFR8 | Not measured | Application-level target |
| NFR9.1 | 1,000 requests per second sustained | 1,000 req/s sustained target for stateless endpoints | NFR9 | Not measured | Application-level target |
