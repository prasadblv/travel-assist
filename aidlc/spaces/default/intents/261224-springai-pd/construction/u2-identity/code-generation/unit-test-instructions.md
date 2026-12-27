# Unit Test Instructions: U2 Identity

> Unit: `u2-identity` (Bolt B2). Built by hand, outside the AI-DLC engine, on 2026-12-25. Methodology: test-after. Run from the workspace root.

## Commands (this unit only)

Unit tests for the identity package (U1 and U2 together, 91 tests):

```
./mvnw -q test -Dtest='com.travelassistant.identity.*Test'
```

Integration tests for U2 (PostgreSQL 15 container, 11 tests):

```
./mvnw -q verify -Dit.test='com.travelassistant.integration.Identity*IT' -Dtest=NONE -DfailIfNoTests=false
```

Integration tests for U1 and U2 together, as CI runs them:

```
./mvnw -q verify -Dit.test='com.travelassistant.integration.Skeleton*IT,com.travelassistant.integration.Identity*IT' -Dtest=NONE -DfailIfNoTests=false
```

Full build, with format check, Checkstyle, every unit and integration test, and the JaCoCo gate at 0.80 (`coverage.minimum` in `pom.xml`):

```
./mvnw -B verify
```

Format fix, if the check fails (google-java-format, the project's formatter):

```
./mvnw -q -B spotless:apply
```

Helm matrix (chart unchanged by U2; run to confirm). zsh needs `${=S}` to split the flag string; bash splits `$S` by itself. Each case must render:

```
for env in dev prod; do for chat in none openai anthropic kimi; do for emb in openai voyage; do
  S="--set app.image.tag=ci --set ingress.host=ci.example.test --set tls.acmeEmail=ci@example.test --set llm.provider=$chat --set embedding.provider=$emb --set qdrant.enabled=false"
  if [ $env = prod ]; then S="$S --set app.existingSecret=ci-secrets --set app.profile=prod"; else S="$S --set app.profile=dev --set secrets.postgresPassword=pg-ci-value --set secrets.jwtSecret=jwt-ci-value-0123456789abcdef0123 --set secrets.travellerPassword=Traveller-ci-1 --set secrets.administratorPassword=Administrator-ci-2"; fi
  case $chat in openai) S="$S --set secrets.openaiApiKey=k --set llm.openai.model=gpt-ci";; anthropic) S="$S --set secrets.anthropicApiKey=k --set llm.anthropic.model=claude-ci";; kimi) S="$S --set secrets.kimiApiKey=k --set llm.kimi.model=kimi-ci";; esac
  case $emb in openai) S="$S --set secrets.openaiApiKey=k";; voyage) S="$S --set secrets.voyageApiKey=k";; esac
  helm template ci deploy/helm/travel-assistant ${=S} >/dev/null && echo "OK $env $chat $emb" || echo "FAIL $env $chat $emb"
done; done; done
helm lint deploy/helm/travel-assistant --set app.image.tag=ci --set app.existingSecret=ci-secrets --set ingress.host=ci.example.test --set tls.acmeEmail=ci@example.test
```

Coverage report of the combined data (after `verify`): `target/site/jacoco/index.html`. Unit-scoped report (not gated): run the unit command with `-Djacoco.destFile=target/jacoco-unit.exec`, then `./mvnw -q -B jacoco:report -Djacoco.dataFile=target/jacoco-unit.exec`.

## Expected results (measured in this build, 2026-12-25)

| Check | Result |
|---|---|
| Unit tests, identity package | 91 run, 0 failures (`./mvnw -B verify`, identity classes: JdbcUserStoreTest 13, TokenServiceTest 16, CallerAuthenticationTest 1, TokenAuthenticationFilterTest 8, AccountControllerTest 6, AccountPageTest 6, AuthControllerTest 8, AdministratorCheckTest 2, AccountServiceTest 12, PasswordRuleTest 6, AdminUserControllerTest 8, JdbcTokenRevocationStoreTest 5) |
| Unit tests, whole build | 205 run, 0 failures |
| Integration tests | 21 run, 0 failures: IdentityAccountIT 11, SkeletonFlowIT 8, SkeletonRestartIT 1, SkeletonDatabaseDownIT 1 |
| Full build | BUILD SUCCESS; Spotless and Checkstyle pass; JaCoCo gate met |
| Coverage, combined (gate data) | bundle line coverage 94.9% (1,034 of 1,089 lines); `identity` 98.1% (309 of 315); the `chat` package passed the gate (its own percentage was not extracted in this run) |
| Coverage, unit-scoped (not gated) | `identity` 88.3% (278 of 315 lines); bundle 89.0% of lines on the unit-scoped run, which excludes integration tests |
| Helm | 16 of 16 render; `helm lint` passes |

Before U2, the same build had 164 unit tests and 10 integration tests (U1's record, `build-and-test-summary.md`). U2 adds 41 unit tests and 11 integration tests.

## Test groups for U2

| Group | Covers | Tests |
|---|---|---|
| Store lookups and password change | BR1.1, BR1.21, BR1.23, BR1.26, BR1.28 | `JdbcUserStoreTest` (new cases) |
| Account service | BR1.20 to BR1.26, BR1.30 | `AccountServiceTest` |
| Administrator check (C6) | BR1.20, A-7 | `AdministratorCheckTest` |
| Create-account endpoint | BR1.20 to BR1.22, BR1.29, BR1.30 | `AdminUserControllerTest` |
| Own-account endpoints | BR1.24, BR1.25, BR1.26, BR1.28, BR1.13 | `AccountControllerTest` |
| Account view (static checks) | BR1.31, BR1.32, accessibility items | `AccountPageTest` |
| Real PostgreSQL flows | AC1.1.1 to AC1.1.4, AC1.4.1 to AC1.4.3, BR1.12, BR1.25 | `IdentityAccountIT` |

## Mocking and data

- Unit tests mock the `UserStore` boundary. The encoder is the production BCrypt at cost 12, so tests cannot pass with a weaker hash.
- Integration tests use a real PostgreSQL 15 container and fixture accounts from the dev profile. Each test class starts its own container.
- Test passwords come from `src/test/resources/application-test.yml` through `TestSecrets`. U2 added `test.credentials.replacement-password` and `test.credentials.initial-password` there.
- Integration tests create their own accounts (`keeper`, `strict`, `changer`, and so on), so one test's password change cannot break another test's sign-in.

## Not run in this build

- No browser run of the Account view (the view is checked by reading the markup and script, as U1's `WebPagesTest` does).
- No GitHub Actions run; the CI line was checked by reading it.
- No load or timing run (see P2.1 in `nfr-requirements/nfr-requirements.md`).
