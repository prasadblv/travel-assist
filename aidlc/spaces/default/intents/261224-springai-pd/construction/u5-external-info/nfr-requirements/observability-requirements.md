# Observability Requirements: U5 External Information

> Unit: `u5-external-info` (Bolt B5). Built from `functional-spec` (O1.1, O1.3, O1.4). U5 inherits U1's observability wiring.

| ID | Requirement | Target | Source | Status | Evidence |
|---|---|---|---|---|---|
| NFR12 | 100% of requests produce traces | 100% | NFR12, O1.1 | Inherited | U1 request filter wraps every request, including U5 adapter calls |
| NFR14 | `travel-agent.request.duration` exported per route | metric exists | NFR14, O1.3 | Inherited | U1 metric keyed by route template |
| O1.4 | `travel-agent.tool.called` defined | metric exists | O1.4 | Met | U5 defines `travel-agent.tool.called` for each adapter call |
