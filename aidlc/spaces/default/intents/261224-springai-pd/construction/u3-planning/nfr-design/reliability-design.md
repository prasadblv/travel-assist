# Reliability Design: U3 Planning

> Unit: `u3-planning` (Bolt B3). Derived from `reliability-requirements.md`.

Sources: `reliability-requirements`, `functional-spec`, `contract-summary`.

| ID | NFR / Rule | Design pattern |
|---|---|---|
| BR2.9 | 30-day purge | U1's `PurgeScheduler` invokes registered `PurgeOperation` beans (contract C9); U3 provides a `PurgeOperation` that hard-deletes plans/conversations older than 30 days in bounded batches. |
| NFR10.1 | Error rate / graceful degradation | Bounded timeouts on knowledge and online tool calls with fallback to empty/unavailable sections so a downstream failure degrades the affected section rather than failing the whole plan (FR5.4, BR2.8). |
| NFR3.1 | LLM failure handling | Shared LLM client failures map to `LLM_TIMEOUT` (504 or 503 per contract mapping), `LLM_UNAVAILABLE` (503) and `LLM_REJECTED` (502/400 per contract) with stable error codes; no provider body leaked (CR1.3). |
