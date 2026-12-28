# Performance Test Instructions

> Generated as an optional Build and Test instruction file (NFR performance targets exist in requirements).

## Scope
This file documents performance validation approach for NFR targets. Local unit/integration tests do not constitute performance validation under load; full load validation belongs to later stages (`performance-validation` if scheduled, or staging environment).

## NFR Performance Targets Identified
| Target ID | Source | Expected Value | Local Executable? |
|---|---|---|---|
| NFR1 / P2.1 | `requirements.md` NFR performance section / `nfr-requirements.md` | 1-second P95 response time guard for account/admin endpoints (NFR P2.1 referenced in U2 summary) | No — requires load testing |
| NFR2, NFR5, NFR6 | `requirements.md` performance NFRs (referenced in U4 summary as not measured under load) | Latency targets under load | No — requires load testing |
| NFR7.1 | Derived NFR target in u3-planning NFR design | `/travel/*` endpoint latency P95 < 800 ms | No — requires load testing |
| NFR11 | Memory target referenced in U4 summary | Memory bound under load | No — requires load testing |

## Local Quick Checks (Non-Load)
Only functional correctness and timeout configuration are verified locally:
- LLM client timeout default 60 s (`app.llm` timeout)
- Embedding client timeout default 30 s (`app.embedding` timeout)
- External info adapter timeouts configured per source (BR5.5)

## Load Testing Approach (For Later Stage / Staging)
- **Tool**: k6 (Grafana) or Locust
- **Environment**: Staging with production-like instance sizing, PostgreSQL 15, Qdrant 1.15.1, and real LLM provider keys (or controlled mock with known latency)
- **Methodology**:
  1. Ramp-up test: 0 → target concurrent users over 5–10 minutes
  2. Steady-state test: expected peak load for 30–60 minutes
  3. Measure P50, P95, P99 latencies, throughput (RPS), error rate, Hikari pool utilization, CPU/memory
- **Pass criteria**: P95 meets target with error rate < 0.5% (NFR10.1) and JaCoCo/build gates unrelated to runtime load

## How to Run Local Timing Smoke (Optional)
```bash
# Run app locally in dev profile and time endpoints with curl; not a substitute for load test
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

## Current Status
- No load or timing run has been executed in Build and Test.
- Performance targets remain **Unverified** locally and are owned by a later validation stage (`performance-validation` or staging deployment verification), not Build and Test.
