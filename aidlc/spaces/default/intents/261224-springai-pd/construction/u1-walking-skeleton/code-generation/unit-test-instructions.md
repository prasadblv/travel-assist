# Unit Test Instructions: U1 Walking Skeleton

> Unit: `u1-walking-skeleton`. Test strategy: standard per component (5 to 8 tests each), plus integration tests at the key boundaries. Methodology: test-after. Scope floor (mvp, feature, enterprise, infra): 80% line coverage, measured by Build and Test on the full suite.

## Framework

- JUnit 5, Spring Boot Test, Spring Security Test, Testcontainers (PostgreSQL 15), AssertJ, Mockito for the store boundary only.
- Test configuration lives in `pom.xml` (surefire and failsafe) and `src/test/resources/application-test.yml`.

## Commands (this unit only)

Run from the workspace root. Each command names this unit's test classes.

- Unit tests for the skeleton, the LLM service layer, and the embedding layer: `./mvnw -q test -Dtest='com.travelassistant.identity.*Test,com.travelassistant.chat.*Test,com.travelassistant.platform.*Test,com.travelassistant.llm.*Test,com.travelassistant.embedding.*Test'`
- Integration tests for the skeleton: `./mvnw -q verify -Dit.test='com.travelassistant.integration.Skeleton*IT' -Dtest=NONE -DfailIfNoTests=false`
- Full build with the coverage gate (change request 2, C12): `./mvnw -B verify` (format check, lint, unit and integration tests, then the JaCoCo gate). It fails below the floor.
- Embedding tests only (change request 3): `./mvnw -q test -Dtest='com.travelassistant.embedding.*Test'` (40 tests: factory 15, collections 4, input type 4, OpenAI 11, Voyage 10).
- Helm checks for the key rule (change request 3, Change 1), run from the workspace root. Lint: `helm lint deploy/helm/travel-assistant --set app.image.tag=ci --set app.existingSecret=ci-secrets --set ingress.host=ci.example.test --set tls.acmeEmail=ci@example.test`. Dev render with the chart creating the Secret: add `--set app.profile=dev --set secrets.postgresPassword=... --set secrets.jwtSecret=... --set secrets.travellerPassword=... --set secrets.administratorPassword=...`, then `--set llm.provider=none|openai|anthropic|kimi --set embedding.provider=openai|voyage` and the keys the case needs (`secrets.openaiApiKey`, `secrets.voyageApiKey`, `secrets.anthropicApiKey`, `secrets.kimiApiKey`). A case with a missing needed key must fail with `helm template`; a case with only the keys it needs must render. Prod: add `--set app.existingSecret=ci-secrets` in place of the dev values; the chart then writes no Secret.

The coverage gate is checked only by `verify`, on the combined unit and integration data. A unit-scoped run does not run the gate.

## Expected coverage targets

- Line coverage 80% for the assembled project (scope floor), checked by Build and Test.
- Coverage gate (change request 2, C12): `./mvnw -B verify` fails when line coverage is below 0.80 for the bundle, or below 0.80 for `com.travelassistant.identity` or `com.travelassistant.chat`. The check uses the combined unit and integration data. No package is excluded. The threshold is `coverage.minimum` in `pom.xml` (0.80).
- Unit-scoped measurement (not gated), against the 80% target, measured for change request 3 on the final code (`./mvnw -q test -Djacoco.destFile=target/jacoco-unit.exec` with the unit-scoped `-Dtest` list, then the JaCoCo report of that file): `identity` 84.3%, `chat` 100.0%, `llm` 95.7%, `embedding` 89.0%, `platform` 77.8%, `shared` 78.7%. These replace the change request 2 figures (`identity` 80.4%, `platform` 82.3%, `shared` 84.3%), which were not reproduced in this run; the `platform` package is below 80% at unit level and its integration tests cover the gap. The earlier change request 1 figures (`identity` 81.8%, `llm` 95.7%, `platform` 77.8%) were measured before change request 2 and differ slightly; the current figures replace them.
- Combined measurement (the gate's data, `./mvnw -B verify`, change request 3): bundle 93.9%; `identity` 97.5%; `chat` 100.0%; `embedding` 89.5%; `llm` 96.2%; `platform` 93.5%; `shared` 83.0%. The gate passes at 0.80 for the bundle, `identity` and `chat`.
- Unit-scoped targets for `identity` and `chat`: at least 80% line coverage on those packages, checked by the unit-scoped run above with a report, not a threshold change.
- Measured unit-scoped coverage after change request 1: `identity` 81.8%, `chat` 100.0%, `llm` 95.7%, `platform` 77.8%. The `platform` package is below 80% at unit level; its integration tests cover the gap (combined coverage is reported by `./mvnw verify`). No coverage threshold was lowered or added.

## Test groups

| Group | Covers | Examples |
|---|---|---|
| Password rule | BR1.14, S1.11 | 11 characters refused; no letter refused; no digit refused; 12 characters with letter and digit accepted |
| Token service | BR1.2, BR1.4, BR1.11, BR1.13 | valid token served; expired (with 60 s skew) refused; revoked refused; bad signature refused; revocation lookup failure gives 503 |
| Token filter | BR1.5, BR1.6 | no header 401 TOKEN_MISSING; Caller built from claims. The management-port exclusion is an integration test (`SkeletonFlowIT.probesAreServedOnlyOnTheManagementPort`), because the filter has no port concept (change request 1, R-07) |
| Login | BR1.1, BR1.3 | correct password 200; wrong password 401 CREDENTIALS_INVALID with no hint |
| Logout | BR1.7 | 204; later request with token 401 TOKEN_INVALID |
| Chat | BR6.2, BR6.3 | empty message 400; unknown conversation 404; another owner 403; fixed reply text |
| Startup checks | BR1.10, BR1.11 | missing key stops start; dev fixture with weak password stops start |
| Purge | BR1.8, R1.4 | expired rows removed; second run deletes nothing new; lock taken |
| Error model | S1.4 | every refusal is Problem Details with a stable code |
| Stores (JDBC) | BR1.1, BR1.7, BR6.2 | user, revocation and conversation stores with mocked `JdbcClient` (change request 1, R-06); real SQL is covered by the integration tests |
| LLM clients | BR1.15, BR1.16 | Anthropic, OpenAI and Kimi request shape, reply parsing, timeout and error mapping over a local JDK HTTP stub; OpenAI test proves logs carry no key, prompt or reply |
| LLM factory | BR1.15 | `none` selects no adapter; unknown provider and missing key, model or URL refuse startup without printing the key |
| Embedding clients (change request 2) | BR1.18 | OpenAI and Voyage request shape (`dimensions` or `output_dimension`, model, Bearer key); vectors returned in input order; batching; timeout, 401, 429 and 503 mapped to codes; a wrong dimension refused; the OpenAI log test proves the key and the text never reach a log line |
| Embedding factory (change request 2) | BR1.17 | openai is the default; voyage builds the Voyage client; a blank model takes the provider default; unknown provider, missing key (names the variable), an unserved model or dimension, a relative URL, and a batch size outside 1 to 1,000 refuse startup; the settings print with the key redacted |
| Embedding collections (change request 2) | BR1.17 | the collection name carries provider, model and dimension; a switch of provider picks another name; a stored dimension that differs refuses start with the rebuild rule |
| Embedding key rule (change request 3, Change 1) | BR1.17 | startup with `voyage` and no OpenAI key builds the Voyage client; `openai` with no Voyage key builds the OpenAI client; `voyage` with no Voyage key is refused naming `VOYAGE_API_KEY`; `openai` with no OpenAI key is refused naming `OPENAI_API_KEY`; no refusal prints a key value (`EmbeddingClientFactoryTest`, 4 new tests) |
| Embedding input type (change request 3, Change 2) | BR1.18 | Voyage body carries `input_type` `document` for DOCUMENT and `query` for QUERY (`VoyageEmbeddingClientTest`); the OpenAI body carries no `input_type` for either value (`OpenAiEmbeddingClientTest`); the interface offers only the typed `embed` call, and a null type is refused before any call (`EmbeddingInputTypeTest`, 4 tests) |
| Helm and CI key rule (change request 3, Change 1) | BR1.15, BR1.17 | not unit tests: `helm lint` and `helm template` for dev and prod across the chat and embedding combinations, and a simulation of the CI key block; the matrix and its results are in `code-summary.md` (change request 3) |

## Mocking and stubbing

- Unit tests mock the store interfaces (`UserStore`, `TokenRevocationStore`, `ConversationStore`). Token service tests use a fixed clock.
- Integration tests use a real PostgreSQL 15 container; no mocks for the database.

## Test data

- Fixture accounts are created only with the `dev` profile test values from environment variables; tests set them in `application-test.yml`, never in source.
- Test passwords meet the password rule (BR1.14). They are read from `src/test/resources/application-test.yml` through `TestSecrets`, never written as literals in test classes (change request 1, R-05).
- The LLM tests use a fake key from `application-test.yml` (`test.credentials.llm-api-key`) and a local stub server; no test calls a real provider.
- The embedding tests use a fake key (`test.credentials.embedding-api-key`) and a local stub server (`EmbeddingStubProvider`); no test calls a real embedding provider. The integration context uses the same fake key for `app.embedding.openai.api-key` so the default provider starts.
- Each integration test uses a fresh schema through Flyway.
