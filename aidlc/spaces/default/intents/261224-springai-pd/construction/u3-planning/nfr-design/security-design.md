# Security Design: U3 Planning

> Unit: `u3-planning` (Bolt B3). Derived from `security-requirements.md` and `functional-spec.md`.

Sources: `security-requirements`, `functional-spec`, `contract-summary`.

| ID | NFR | Design pattern |
|---|---|---|
| NFR15.1 | Token authentication | U1's JWT filter authenticates all non-public planning endpoints; 401 `TOKEN_MISSING`/`TOKEN_INVALID` without valid token (BR2.1). |
| NFR15.2 | Owner-only plan access | Ownership verified on every plan/detail read (owner user id from token `Caller`, never client-supplied); 403 `NOT_OWNER` or 404 `NOT_FOUND` for other users' plans (BR2.5). |
| NFR15.3 | Owner-scoped queries and secrets | Repository queries filter by owner user id; secrets (LLM keys `OPENAI_API_KEY`/`ANTHROPIC_API_KEY`/etc.) read only from environment and never logged (CR1.2, CR3.1). Database row filtering enforced in queries; RLS session-context (`app.user_id`) depends on DB role setup and is not claimed as verified. |
| NFR13.1 | Transport security | HTTPS/TLS 1.2+ termination at ingress (inherited platform concern, unchanged in U3). |
