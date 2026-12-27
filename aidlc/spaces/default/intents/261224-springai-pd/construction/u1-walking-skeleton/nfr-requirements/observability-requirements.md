# Observability Requirements: U1 Walking Skeleton

> Unit: `u1-walking-skeleton`. Q3 A: JSON logs, OpenTelemetry traces, and the metrics named in NFR14.

| ID | Requirement | Source |
|---|---|---|
| NFR5.1 (O1.1) | 100% of requests produce a trace | NFR12 |
| NFR5.2 (O1.2) | Each request logs its outcome as JSON, with the trace id and no password or token | NFR15, Q3 A |
| NFR5.3 (O1.3) | The metric `travel-agent.request.duration` is exported for every route | NFR14 |
| NFR5.4 (O1.4) | The metric `travel-agent.tool.called` is defined but not used by the skeleton (no tools yet) | NFR14 |
| NFR5.5 (O1.5) | Sign-in failures are counted in a log field so they can be alerted on later | BR1.3 |
| NFR5.6 (O1.6) | The metrics `travel-agent.rag.search.duration`, `travel-agent.embedding.error`, and `travel-agent.vector.search.ratio` are added with U4; NFR14 is therefore partly met by this unit (two of five metrics now, three later) | NFR14 |
