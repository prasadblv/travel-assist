# Monitoring Design: U1 Walking Skeleton

> Unit: `u1-walking-skeleton`. Built from `nfr-design/observability-design.md` and `nfr-requirements/observability-requirements.md`.

| Signal | Source | Destination | Used for |
|---|---|---|---|
| Traces | OpenTelemetry Java 1.16, OTLP exporter (O1.1) | Cluster OpenTelemetry collector | Every request, 100% (NFR12) |
| Request log | JSON line per request (O1.2) | Cluster log collector | Investigation; no tokens, passwords, or message text |
| `travel-agent.request.duration` | Route timer (O1.3) | Metrics backend | Latency guards (P1.1 to P1.3) |
| `travel-agent.tool.called` | Defined, not used (O1.4) | Metrics backend | Used from U5 |
| Sign-in failure count | Log field with reason code (O1.5) | Log-based alert, added later | Brute-force watch (S1.13) |
| Liveness and readiness | Management port (R1.5) | Kubernetes probes | Restart and traffic control |

## Alerts for the skeleton
- Readiness failing for more than 2 minutes: alert the on-call person.
- Request duration P95 above the P1.1 guard for 10 minutes: warning, not a page.
- No other alerts in this unit; the NFR14 metrics for U4 and U5 add their own.
