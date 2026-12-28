# Performance Design: U3 Planning

> Unit: `u3-planning` (Bolt B3). Derived from `performance-requirements.md` and `functional-spec.md`.

Sources: `performance-requirements`, `functional-spec`, `tech-stack-decisions`.

| ID | NFR | Design pattern |
|---|---|---|
| NFR1.1 | Plan generation latency | Parallel/bounded gathering of knowledge (C7) and online data (C8) with configured timeouts (`knowledge-timeout` 5 s, `online-timeout` 3 s), model call timeout (`model-timeout` 60 s ceiling). Fast-path provider timeout configured lower in deployments to meet P95 < 2 s target; on timeout of tools/knowledge the plan returns degraded sections rather than waiting. Not measured in this build. |
| NFR7.1 | `/travel/*` endpoint latency (P95 < 800 ms) | Indexed primary-key lookups by `document_id`/plan id and owner id; bounded query result sets; no external LLM call on detail/status endpoints. |
| NFR10.1 | Error rate under load (< 0.5%) | Graceful degradation on non-fatal tool failures (FR5.4) reduces failed-plan count under downstream pressure. |
