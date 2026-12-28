# Unit Test Instructions: U4 Knowledge

> Unit: `u4-knowledge` (Bolt B4). Test strategy: Standard (test-after).

## Framework and configuration

- JUnit 5 (Jupiter) via `spring-boot-starter-test`; Mockito for mocking/stubbing (`KnowledgeFakes`, `KnowledgeRig`, `QdrantStub`); Spring MVC `@WebMvcTest`/standalone MockMvc for controller tests (`KnowledgeAdminControllerTest`).
- Existing Maven Surefire/Failsafe setup in `pom.xml`; test profile configuration in `src/test/resources/application-test.yml` (sets `app.knowledge.startup-check=false` for non-Qdrant tests).
- Build after test: `./mvnw -B test-compile` (already configured in project).

## How to run this Unit's tests

Unit-scoped command (runs from workspace root):

```bash
./mvnw -B test -Dtest='com.travelassistant.knowledge.*Test'
```

Integration boundary test for this unit (requires Docker for PostgreSQL 15 and Qdrant 1.15.1 test containers; `-Dtest=NONE` skips Surefire unit tests so other units' unit tests are not re-run):

```bash
./mvnw -B verify -Dit.test='KnowledgeFlowIT' -Dtest=NONE -DfailIfNoTests=false
```

## Full-suite coverage check (Build and Test, once per project)

The following is the human-authorized full verification command, run once for the whole assembled project by Build and Test (not a per-unit command):

```bash
./mvnw -B verify
```

## Expected coverage targets

- Standard test volume: 5–8 tests per component covering happy paths and failure/edge cases (actual U4 knowledge package suite: 92 unit tests).
- Project line-coverage floor: 80% JaCoCo line coverage measured on the full assembled test suite by Build and Test (not changed or relaxed by this unit).

## Mocking/stubbing guidance

- External embedding calls are stubbed (`KnowledgeEmbeddingStub` for integration tests; fake `EmbeddingClient` in unit tests). No live OpenAI or Voyage calls are required.
- Qdrant interactions use `QdrantStub` / fake `KnowledgeVectorStore` in unit tests; `KnowledgeFlowIT` runs against a real Qdrant container.

## Test data management

- Test files use in-memory byte arrays / strings and temporary test fixtures inside `KnowledgeRig`; no external files or secrets required.
- Database state for integration tests is created per test context via Flyway migrations and cleaned between tests.
