# Observability Design: U1 Walking Skeleton

> Unit: `u1-walking-skeleton`. Built from `nfr-requirements/observability-requirements.md` (O1.1 to O1.6) and Q4 A.

| Signal | Design | Requirement |
|---|---|---|
| Traces | OpenTelemetry Java 1.16 instruments every request; OTLP exporter to the cluster collector | O1.1 |
| Request log | One JSON line per request: trace id, route, status, duration. No token, password, or message text (Q4 A) | O1.2 |
| Metric `travel-agent.request.duration` | Recorded per route | O1.3 |
| Metric `travel-agent.tool.called` | Defined, not used by the skeleton | O1.4 |
| Sign-in failures | Counted in the log with a reason code, for alerts later | O1.5 |
| Other NFR14 metrics | Added with U4 | O1.6 |
| Health | Management port (see reliability design) | R1.5 |
