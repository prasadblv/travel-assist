# Integration Test Instructions

> Strategy: Standard. Cross-unit and boundary integration tests for Spring AI Travel Assistant.

## Framework and Configuration
- JUnit 5 (Jupiter), Spring Boot Test, Spring Security Test
- Testcontainers for PostgreSQL 15 (`postgres:15` image) and Qdrant 1.15.1
- Spring Boot Testcontainers lifecycle annotations (`@Testcontainers`, `@ServiceConnection` or `@Container` with dynamic property source)
- Failsafe plugin runs `*IT` classes during `verify` phase
- Test configuration: `src/test/resources/application-test.yml`

## How to Run Integration Tests

### Full integration suite (part of `./mvnw -B verify`)
```bash
./mvnw -B verify
```
Runs all `*IT` classes in `src/test/java/com/travelassistant/integration/` plus unit tests and the JaCoCo gate.

### Scoped integration runs
```bash
# U1 skeleton: sign-in, token check, chat, probes, purge, database down
./mvnw -q verify -Dit.test='com.travelassistant.integration.Skeleton*IT' -Dtest=NONE -DfailIfNoTests=false

# U2 identity: account creation, password change, profile, admin checks
./mvnw -q verify -Dit.test='com.travelassistant.integration.Identity*IT' -Dtest=NONE -DfailIfNoTests=false

# U4 knowledge: document load, replace, delete, list, query, retrieval against real Postgres + Qdrant
./mvnw -B verify -Dit.test='KnowledgeFlowIT' -Dtest=NONE -DfailIfNoTests=false
```

## Key Boundary Tests (Cross-Unit)

| Test Area | Units Involved | Boundary / Interaction | Expected Result |
|---|---|---|---|
| Sign-in and token propagation | U1, U2 | `POST /api/v1/login` → Bearer token → subsequent `/api/v1/travel/*` calls | Token accepted; Caller claims populated |
| Token revocation on logout | U1 | `POST /api/v1/logout` → subsequent protected call | 401 `TOKEN_INVALID` |
| Management port isolation | U1 | `/actuator/health/*` on app port vs management port 8081 | App port returns 401; management port returns 200 |
| Admin account creation + role check | U1, U2, U4 | Admin creates user; Traveller tries admin endpoints | Traveller gets 403 `ROLE_REQUIRED`; Admin succeeds |
| Password change and token validity | U1, U2 | Password change → old token still works per U2 design | Tokens issued before change stay valid |
| Knowledge retrieval for planning | U4, U3 (C7) | `KnowledgeRetrieval.retrieveForPlan` internal contract | Returns knowledge matches or empty result without error |
| Online info gathering | U5, U3 (C8) | Weather/hotels/attractions adapters called by planning | Independent timeout/failure handling; one failure degrades section not whole plan |
| Document replace concurrency | U4 | Two concurrent replacements with revision check | Loser gets 409 `CONCURRENT_UPDATE`; winner's vectors untouched |
| Daily purge | U1, U3 (C9) | `PurgeOperation` beans invoked by `PurgeScheduler` | Plans/conversations >30 days hard-deleted; younger kept |

## Expected Coverage Targets
- **Project line-coverage floor**: 80% JaCoCo line coverage on combined unit + integration data (`pom.xml` `coverage.minimum` = 0.80) for the bundle and `identity`, `chat`, and `planning` packages.
- **Unit-scoped (non-gated) targets**: `identity` and `chat` ≥ 80% line coverage at unit level (U1 unit-test-instructions target). Other packages follow standard test-after strategy.

## Test Data Management
- Test passwords and LLM keys come from `application-test.yml` via `TestSecrets`, never hardcoded in test classes.
- Integration tests create isolated schemas via Flyway migrations and clean up between tests.
- External LLM and embedding calls use local stub servers (`KnowledgeEmbeddingStub`, LLM JDK HTTP stub); no live provider calls are required.
