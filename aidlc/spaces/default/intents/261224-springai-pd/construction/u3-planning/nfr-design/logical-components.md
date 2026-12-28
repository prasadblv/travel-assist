# Logical Components: U3 Planning

> Unit: `u3-planning` (Bolt B3). Component boundaries and failure domains from `functional-spec` and `tech-stack-decisions`.

Sources: `performance-requirements`, `security-requirements`, `scalability-requirements`, `reliability-requirements`, `observability-requirements`, `tech-stack-decisions`, `functional-spec`, `contract-summary`.

| Component | Responsibility | Failure Domain | Blast Radius |
|---|---|---|---|
| Planning controller(s) | Chat messages, plan CRUD, plan details and travel endpoints (C2, C3) | Application pod | Caller request |
| Planning orchestration service | Intent classification, knowledge retrieval (C7), LLM call, tool calls (C8), plan persistence | Application pod | One plan request; graceful degradation on tool failure |
| LLM client adapter | Calls configured chat provider (`none`/`anthropic`/`openai`/`kimi`) with timeout and failure codes | External LLM provider | LLM generation step; stable codes `LLM_TIMEOUT`, `LLM_UNAVAILABLE`, `LLM_REJECTED` |
| Plan persistence store | PostgreSQL plan/conversation storage with per-user filtering | PostgreSQL | Plan persistence and listing |
| Purge operation | Daily purge of plans/conversations older than 30 days (BR2.9, FR7.1) | Scheduled job | Expired rows only |
