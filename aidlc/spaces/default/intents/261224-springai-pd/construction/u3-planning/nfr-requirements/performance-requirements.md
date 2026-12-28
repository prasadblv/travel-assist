# Performance Requirements: U3 Planning

> Unit: `u3-planning` (Bolt B3). Derived targets from `requirements.md` NFR1, NFR7, NFR8, NFR9, NFR10.

| ID | Requirement | Target | Source | Status | Evidence |
|---|---|---|---|---|---|
| NFR1.1 | Plan generation end-to-end budget | P95 < 2 s for the normal fast path; worst-case external timeouts bounded by `model-timeout` (60 s), `knowledge-timeout` (5 s) and `online-timeout` (3 s) with parallel/bounded gathering so tail falls back to partial plan rather than failing | NFR1 | Not measured | Latency budget share: knowledge retrieval up to 5 s timeout (U4 sub-budget 200 ms P95), online tools parallel under 3 s timeout, LLM generation bounded by `model-timeout`. No load test run; 60 s LLM timeout is a safety ceiling, not a typical target |
| NFR7.1 | Travel details API latency | P95 < 800 ms for U3's `/travel/*` detail/plan/status endpoints | NFR7 | Not measured | Owner of C3 endpoints per functional spec |
| NFR8.1 | Concurrent planning requests | Target 1,000 concurrent users for stateless reads; LLM-backed plan creation bounded by external provider quota and pool size | NFR8 | Not measured | Inherited platform pool limits |
| NFR9.1 | Request throughput | Target 1,000 req/s sustained for stateless endpoints; LLM-backed generation bounded by provider throughput | NFR9 | Not measured | No load test run |
| NFR10.1 | Error rate under load | Below 0.5% for U3 endpoints under target load | NFR10 | Not measured | Online tool failures degrade gracefully rather than failing the plan (FR5.4) |
