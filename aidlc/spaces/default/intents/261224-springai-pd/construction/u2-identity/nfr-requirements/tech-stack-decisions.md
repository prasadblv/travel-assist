# Tech Stack Decisions: U2 Identity

> Unit: `u2-identity` (Bolt B2). Built from `functional-spec` (account endpoints) and `rules` (BCrypt, row-level security). Built by hand, outside the AI-DLC engine, on 2026-12-25. Sources: `inception/requirements-analysis/requirements.md` (Technical constraints: Java 21, Spring Boot 4.1.x, PostgreSQL 15).

## Java and Build

- **Java 21** — project-wide standard (requirements.md Technical constraints)
- **Spring Boot 4.1.x** — project-wide standard (requirements.md Technical constraints)
- **Build**: Maven (`./mvnw -B verify`), managed by U1's parent `pom.xml`

## Database

- **PostgreSQL 15** — project-wide standard (requirements.md Technical constraints)
- U2 shares the `app_user` table owned by U1; no new tables, columns, or indexes are added by U2
- Unique constraints `app_user_username_key` and `app_user_email_key` are enforced by U1's `V1__skeleton.sql` migration

## Security

- **BCrypt cost 12** — password hashing cost (BR1.1, BR1.14, S1.12)
- **No secrets in source** — all credentials come from environment variables (NFR15)
- **Row-level security** — enforced by U1's PostgreSQL configuration (NFR15)

## Testing

- **JUnit 5 + Testcontainers** — test framework (U1's `pom.xml` configuration)
- **JaCoCo 80% coverage gate** — applied to identity and chat packages (U1's `pom.xml`, BR1.19)
