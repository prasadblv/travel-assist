# Build Instructions: Spring AI Travel Assistant

> Build and Test stage (3.6). Built from all unit code-generation outputs under `construction/*/code-generation/`.

## Prerequisites
- **JDK 21** (required for Spring Boot 3.x and Spring AI)
- **Maven Wrapper** (`./mvnw`, pinned to Maven 3.9.16)
- **Docker** (required for Testcontainers: PostgreSQL 15 and Qdrant 1.15.1 integration tests)
- **Helm 4.x** (for chart lint/template checks)
- **GitHub CLI or Actions** (CI not run locally)

## Environment Variables
Local development (`dev` profile) requires:
```bash
export APP_JWT_SECRET=<at least 32 bytes, 64+ chars recommended>
export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/travel
export SPRING_DATASOURCE_USERNAME=travel
export SPRING_DATASOURCE_PASSWORD=<password>
export TRAVELLER_PASSWORD=<dev fixture password>
export ADMINISTRATOR_PASSWORD=<dev fixture password>
export EMBEDDING_PROVIDER=openai  # or voyage
export OPENAI_API_KEY=<if using OpenAI embedding or chat>
# Optional LLM chat provider:
export LLM_PROVIDER=none  # none | openai | anthropic | kimi
```

For tests, `src/test/resources/application-test.yml` provides test credentials and disables Qdrant startup check for non-Qdrant tests (`app.knowledge.startup-check=false`). Integration tests start their own PostgreSQL 15 and Qdrant 1.15.1 containers via Testcontainers.

## Dependency Installation
Maven wrapper resolves dependencies automatically on first run:
```bash
./mvnw -q -B compile
```

## Build Commands
### Compile and test-compile
```bash
./mvnw -B compile
./mvnw -B test-compile
```

### Full build with format, lint, all tests, and coverage gate (canonical)
```bash
./mvnw -B verify
```
This runs:
- `spotless:check` (google-java-format 1.28.0)
- `checkstyle:check` (0 violations required)
- Surefire unit tests
- Failsafe integration tests (Testcontainers)
- `jacoco:check` coverage gate: bundle line coverage ≥ 0.80, plus `com.travelassistant.identity`, `com.travelassistant.chat`, and `com.travelassistant.planning` each ≥ 0.80 on combined unit+integration data (`pom.xml` property `coverage.minimum` = 0.80)

### Unit-scoped commands (deduplicated across units)
Run each distinct command once:
```bash
# U1 identity, chat, platform, llm, embedding unit tests
./mvnw -q test -Dtest='com.travelassistant.identity.*Test,com.travelassistant.chat.*Test,com.travelassistant.platform.*Test,com.travelassistant.llm.*Test,com.travelassistant.embedding.*Test'

# U2 identity unit tests
./mvnw -q test -Dtest='com.travelassistant.identity.*Test'

# U3 planning and chat unit tests (optional faster targeted run; canonical ./mvnw -B verify already run above)
./mvnw -B test -Dtest='com.travelassistant.planning.*Test,com.travelassistant.chat.*Test'

# U4 knowledge unit tests
./mvnw -B test -Dtest='com.travelassistant.knowledge.*Test'

# U5 external info unit tests
./mvnw -B verify -Dtest='com.travelassistant.externalinfo.*Test' -DfailIfNoTests=false
```
Note: U1's command subsumes U2's identity unit test command (`com.travelassistant.identity.*Test` is a subset). When deduplicating, run the broader U1 command once and skip the narrower U2 identity-only command.

### Integration-only commands (deduplicated)
```bash
# U1 skeleton integration tests
./mvnw -q verify -Dit.test='com.travelassistant.integration.Skeleton*IT' -Dtest=NONE -DfailIfNoTests=false

# U2 identity integration tests
./mvnw -q verify -Dit.test='com.travelassistant.integration.Identity*IT' -Dtest=NONE -DfailIfNoTests=false

# U4 knowledge integration tests
./mvnw -B verify -Dit.test='KnowledgeFlowIT' -Dtest=NONE -DfailIfNoTests=false
```

## Build Verification
- Format check: `./mvnw -B spotless:check` (or `spotless:apply` to fix)
- Lint: `./mvnw -B checkstyle:check`
- Coverage report after `verify`: `target/site/jacoco/index.html`
- Helm chart validation:
  ```bash
  helm lint deploy/helm/travel-assistant --set app.image.tag=ci --set app.existingSecret=ci-secrets --set ingress.host=ci.example.test --set tls.acmeEmail=ci@example.test
  ```
- Helm render matrix (16 combinations of dev/prod, chat provider none/openai/anthropic/kimi, embedding provider openai/voyage): see `u2-identity/code-generation/unit-test-instructions.md`

## Troubleshooting
- **Docker socket errors**: Integration tests require a running Docker daemon. Restart Docker Desktop if Testcontainers reports "Could not find a valid Docker environment".
- **Port conflicts**: Tests allocate random ports and ephemeral containers; ensure no stale containers hold ports.
- **JaCoCo gate failure**: Do not lower `coverage.minimum`. Investigate uncovered lines and add tests, or check if exclusions are improperly configured. Never weaken thresholds.
- **Spotless failures**: Run `./mvnw -B spotless:apply` to auto-format, then re-run `verify`.
- **Checkstyle failures**: Fix reported violations in source; do not suppress rules to pass.
- **Maven memory**: `.mvn/jvm.config` includes `--add-exports` needed for google-java-format on JDK 21.
