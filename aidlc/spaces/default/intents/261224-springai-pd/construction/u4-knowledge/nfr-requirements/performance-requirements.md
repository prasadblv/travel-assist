# Performance Requirements: U4 Knowledge

> Unit: `u4-knowledge` (Bolt B4). Derived from `nfr-requirements.md` and `requirements.md`.

| ID | Requirement | Target | Source | Status | Evidence |
|---|---|---|---|---|---|
| NFR2.1 | End-to-end successful search latency (query embedding + Qdrant + PostgreSQL catalogue lookup) | P95 under 200 ms on completed searches | NFR2 | Not measured | Timer `travel-agent.rag.search.duration` records only completed searches. Includes external query embedding (provider timeout 30 s) and PostgreSQL lookup. No load test run |
| NFR5.1 | Load API latency envelope | P95 under 500 ms for documents that fit in one embedding batch (up to ~83 KB at 1,000-char chunks with 150-char overlap, max 100 chunks per batch) | NFR5 | Not measured | One embedding call per batch (provider timeout 30 s, batch size 100) and one Qdrant write (timeout 5 s). Larger files make multiple sequential calls and are outside the 500 ms envelope. No load timer is implemented |
| NFR6.1 | Qdrant-only retrieval latency | P95 under 150 ms from Qdrant | NFR6 | Not measured | No Qdrant-only timer exists in `src/main` or `src/test` (`travel-agent.rag.qdrant.duration` is not implemented). Single Qdrant query, payload returned with hit |
