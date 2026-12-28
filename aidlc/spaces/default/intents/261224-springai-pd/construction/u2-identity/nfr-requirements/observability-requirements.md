# Observability Requirements: U2 Identity

> Unit: `u2-identity` (Bolt B2). Built from `functional-spec` (O1.1, O1.3). Built by hand, outside the AI-DLC engine, on 2026-12-25. Sources: NFR12, NFR14.

| ID | Requirement | Target | Source | Status | Evidence |
|---|---|---|---|---|---|
| NFR12 | 100% of requests produce traces | 100% | NFR12, O1.1 | Inherited | U1 request filter wraps every request, including U2 endpoints |
| NFR14 | `travel-agent.request.duration` is exported per route | the metric exists for the new routes | NFR14, O1.3 | Inherited | U1 metric is keyed by route template, so `/api/v1/account` and `/api/v1/admin/users` appear without change |
