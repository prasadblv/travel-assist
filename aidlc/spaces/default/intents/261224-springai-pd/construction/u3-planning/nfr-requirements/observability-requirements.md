# Observability Requirements: U3 Planning

> Unit: `u3-planning` (Bolt B3). U3 inherits U1's observability wiring.

| ID | Requirement | Target | Source | Status | Evidence |
|---|---|---|---|---|---|
| NFR12.1 | 100% of requests produce traces | 100% | NFR12 | Inherited | U1 request filter wraps all requests including U3 routes |
| NFR14.1 | `travel-agent.request.duration` per route | Metric exported per route template | NFR14 | Inherited | U1 metric keyed by route template |
| NFR14.2 | `travel-agent.tool.called` for LLM and tool calls | Counter defined for LLM and tool invocations | NFR14 | Met | U3 tool/LLM invocation counter |
