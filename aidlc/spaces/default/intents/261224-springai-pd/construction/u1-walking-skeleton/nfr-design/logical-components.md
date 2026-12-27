# Logical Components: U1 Walking Skeleton

> Unit: `u1-walking-skeleton`. The runtime pieces that carry the design, mapped to the Java modules of the unit. Technology: Spring Boot 4.1.x, Spring Security, PostgreSQL 15, Flyway.

| Logical component | Responsibility | Depends on |
|---|---|---|
| Auth filter | Reads the Bearer token, validates it, builds the Caller | TokenService |
| TokenService (contract C5) | Issues, validates, and revokes tokens; checks revocation in PostgreSQL | key from environment; `token_revocation` |
| Login endpoint | Checks credentials against `app_user` (BCrypt), issues a token | TokenService, UserStore |
| UserStore | Reads and writes `app_user`; password rule via the shared validator | PostgreSQL |
| Chat endpoint (skeleton) | Stores the exchange in `conversation` and returns the fixed reply | Caller, ConversationStore |
| ConversationStore | Writes and reads `conversation`; owner check (BR6.3) | PostgreSQL |
| PurgeScheduler | Daily job, advisory lock, calls each registered PurgeOperation | PurgeOperation registry |
| StartupChecks | At startup: refuses to start without the signing key; in development, creates fixture accounts from environment passwords and checks them against the password rule (BR1.10, BR1.11, BR1.14) | key and fixture passwords from environment; UserStore; password rule |
| Request logger | One JSON line per request with trace id, route, status, duration; feeds the metrics in O1.3 to O1.5 | OpenTelemetry |
| Web pages | Sign-in page (BR6.1) and minimal chat page (BR6.2); token kept in page memory; cleared on 401 | Login and Chat endpoints |
| Management endpoints | Liveness and readiness on the management port | database connectivity |
| Error handler | Maps refusals to Problem Details with stable codes | none |
