# Tech Stack Decisions: U3 Planning

> Unit: `u3-planning` (Bolt B3). Derived from `functional-design/functional-spec.md`, `rules.md` and `nfr-design/`.

- Java 21 and Spring Boot 4.1.x (project stack).
- PostgreSQL 15 for plans and conversation persistence, with row-level security for per-user ownership (NFR15, BR2.6).
- Chat model provider selected by `app.llm.provider` (`none` default, `anthropic`, `openai`, `kimi`), per CR1.2; model timeout 60 s (`app.planning.model-timeout`).
- Knowledge retrieval via U4's `KnowledgeRetrieval` port (contract C7) with planning knowledge timeout 5 s (`PLANNING_KNOWLEDGE_TIMEOUT`).
- Online tools (weather, hotels, attractions) via U5's `OnlineInfo` port (contract C8) with online timeout 3 s (`PLANNING_ONLINE_TIMEOUT`).
- Plan generation timeout budget: P95 under 2 s (NFR1); graceful degradation when an online source or knowledge retrieval fails (FR5.4, BR2.x).
- Daily purge of 30-day-old plans and conversations (FR7.1) via platform `PurgeOperation`.

Sources: `functional-spec` (`functional-spec.md`), `rules` (`rules.md`), `requirements` (`requirements.md`), `contract-summary` (`contract-summary.md`).
