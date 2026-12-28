# Performance Requirements: U2 Identity

> Unit: `u2-identity` (Bolt B2). Built from `functional-spec` (P2.1 guard). Built by hand, outside the AI-DLC engine, on 2026-12-25.

| ID | Requirement | Target | Source | Status | Evidence |
|---|---|---|---|---|---|
| P2.1 (guard) | Account create and password change respond within 1 second at the 95th percentile at one user | P95 under 1 s | Set by this unit | Not measured | BCrypt at cost 12 is the main cost (one hash per create or change, plus one check on change). No timing was taken in this build |
