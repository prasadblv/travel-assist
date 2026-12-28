# Reliability Requirements: U3 Planning

> Unit: `u3-planning` (Bolt B3). Derived from `rules.md` (BR2.8, BR2.9, BR2.11) and `requirements.md` FR5.4.

| ID | Requirement | Target | Source | Status | Evidence |
|---|---|---|---|---|---|
| BR2.9 | Purge plans/conversations older than 30 days | Hard delete after 30 days | FR7.1 | Met | PurgeOperation called by U1 scheduler |
| BR2.8 | Graceful degradation on online tool or knowledge failure | Failed weather/hotel/attraction or knowledge call returns a plan with unavailable section / fallback context, not a failed plan | FR5.4, BR2.8, BR2.11 | Met | Bounded timeouts on knowledge/online calls and failure fallback |
| NFR3.1 | LLM failure handling | LLM failures mapped to `LLM_TIMEOUT`, `LLM_UNAVAILABLE` or `LLM_REJECTED`; plan still handled per failure rule | CR1.3 | Met | Shared LLM layer codes mapped at planning boundary |
