# Scalability Design: U3 Planning

> Unit: `u3-planning` (Bolt B3). Derived from `scalability-requirements.md`.

Sources: `scalability-requirements`, `performance-requirements`, `tech-stack-decisions`.

| ID | NFR | Design pattern |
|---|---|---|
| NFR8.1 | Concurrency (1,000 users target) | Stateless application pods can scale horizontally; effective concurrency is bounded by Hikari pool size (`maximum-pool-size: 10`) and external LLM provider quota. LLM-bound calls are isolated to planning endpoints so read endpoints share pool fairly; autoscaling/read replicas are not configured in this build. |
| NFR9.1 | Throughput (1,000 RPS target) | Stateless endpoints scale with pod count and DB pool capacity; 1,000 RPS sustained for LLM-backed plan generation requires horizontal pod scaling and provider rate-quota increase not configured here. Not measured. |
