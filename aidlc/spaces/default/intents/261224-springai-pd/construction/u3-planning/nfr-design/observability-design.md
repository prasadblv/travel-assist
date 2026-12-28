# Observability Design: U3 Planning

> Unit: `u3-planning` (Bolt B3). Derived from `observability-requirements.md`.

Sources: `observability-requirements`, `functional-spec`, `tech-stack-decisions`.

| ID | NFR | Design pattern |
|---|---|---|
| NFR12.1 | Trace coverage (100%) | U1 request filter wraps all U3 endpoints and creates a span per request; OTLP export controlled by `OTEL_EXPORTER_OTLP_ENDPOINT`. |
| NFR14.1 | Request duration metric | `travel-agent.request.duration` recorded by route template (not raw path, avoiding high-cardinality IDs). |
| NFR14.2 | Tool/LLM call metric | `travel-agent.tool.called` counter with tags for tool/model provider and outcome (no prompt text, user text or keys in tags). |
