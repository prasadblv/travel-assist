# Code Summary: U1 Walking Skeleton (Bolt B1)

> Unit `u1-walking-skeleton`. Built from the approved 23-step plan (`code-generation-plan.md`), test-after. Change request 1 (review findings R-01 to R-08, and the multi-provider LLM service layer) is recorded in the plan's "Change request 1" section. Application code is at the workspace root; this folder holds the records.

## What was built

- **Sign-in and sign-out**: `POST /api/v1/login` returns a 60-minute HS256 token (Nimbus JOSE); `POST /api/v1/logout` revokes the token (204). Passwords are BCrypt cost 12.
- **Token check**: every request needs a Bearer token except the public routes `/`, `/chat`, `/index.html`, `/app.js`, `/app.css`, `/favicon.ico` and `/api/v1/login` (BR1.5, change request 1). The management probes `/actuator/health/liveness` and `/actuator/health/readiness` are unauthenticated only on the management port 8081. Refusals are `TOKEN_MISSING` and `TOKEN_INVALID` (RFC 9457 Problem Details). Revocation lookups fail closed with 503 `DATABASE_UNAVAILABLE`.
- **Chat**: `POST /api/v1/chat/messages` returns the fixed reply "Planning will arrive in a later release." Conversations are owner-checked (`NOT_FOUND`, `NOT_OWNER`). Messages are stored in `conversation_message`. The chat endpoint does not call a model (BR1.15 default `none`).
- **LLM service layer (change request 1, package `com.travelassistant.llm`)**: one chat model adapter is chosen by `app.llm.provider` (`none`, `anthropic`, `openai`, `kimi`; default `none`). Each provider has its own base URL, model, key (from an environment variable), timeout (60 s) and reply limit (1,024 tokens). An unknown provider, or a chosen provider missing its key, model or URL, stops startup with a message that names the setting and variable, never the key value.
  - `AnthropicLlmClient`: `POST {base}/v1/messages`, headers `x-api-key` and `anthropic-version: 2023-06-01`; system prompt as a top-level field; text blocks joined.
  - `OpenAiLlmClient` and `KimiLlmClient`: both extend `OpenAiCompatibleLlmClient`: `POST {base}/chat/completions`, `Authorization: Bearer`, `max_completion_tokens`, reply in `choices[0].message.content`.
  - `LlmHttpTransport`: the JDK `java.net.http.HttpClient` (HTTP/1.1); no new dependency. Maps failures to `LLM_TIMEOUT`, `LLM_UNAVAILABLE` (unreachable, 429, 5xx, no text, non-JSON reply) and `LLM_REJECTED` (other 4xx). Logs provider, model, status or outcome, and duration only.
  - `LlmProperties` (record, `app.llm`) redacts the key in `toString`.
  - OpenAI remains the embedding provider for the vector store (text-embedding-3-small, 1,536 dimensions), unchanged.
- **Web**: one page serves `/` and `/chat` (sign-in and chat). The token is kept only in a JavaScript variable. Messages render as text only. The CSP forbids inline script and style. Interactive elements carry `data-testid`.
- **Storage**: Flyway `V1__skeleton.sql` on PostgreSQL 15 (`app_user`, `token_revocation`, `conversation`, `conversation_message`, indexes). The JDBC stores take a `JdbcClient`.
- **Platform**: startup checks (signing key required; dev fixtures), daily purge with a PostgreSQL advisory lock, JSON request log, OpenTelemetry traces (OTLP HTTP), management port 8081 with liveness and readiness.
- **Delivery**: `Dockerfile` (multi-stage, Java 21, uid 1000), `.github/workflows/ci.yml` (pushes the image on every non-PR event; manual production runs only from `main`; provider key chosen by `vars.LLM_PROVIDER` and checked non-empty), `scripts/smoke.sh`, and the Helm chart (`llm.provider` and per-provider models; `secret.yaml` writes only the chosen provider's key in the dev profile; `networkPolicy.probeCidr`).

## Change request 1: review findings

| Finding | Severity | Status | What changed |
|---|---|---|---|
| R-01 | Major | Fixed | `ci.yml`: the image is built and pushed on `push`, `tag` and `workflow_dispatch` (not on pull requests). Manual production runs are limited to `refs/heads/main` (the `if` condition). The production run deploys the SHA tag this run pushed. Not run on GitHub. |
| R-02 | Major | Fixed | BR1.5 and S1.2 name the public routes; `SecurityConfig.PUBLIC_PATHS` matches the list exactly. |
| R-03 | Minor | Fixed | Probes are no longer matched on the application port by a permitAll rule. A separate highest-precedence chain permits `/actuator/health/liveness|readiness` only when the request local port equals the management port; application-port probes get 401 `TOKEN_MISSING`. Verified by `SkeletonFlowIT.probesAreServedOnlyOnTheManagementPort`. |
| R-04 | Minor | Fixed | `traceability.json` has a `rule_coverage` array for BR1.1 to BR1.16. BR1.9 is covered by `AuthControllerTest.repeatedWrongPasswordsDoNotLockTheAccount`. BR1.12 is recorded as not applicable: password change is U2 work and no U1 code path exists. |
| R-05 | Minor | Fixed | Test passwords and the LLM test key are in `src/test/resources/application-test.yml`, read by `TestSecrets`. The only remaining literal is a validator input in `PasswordRuleTest` (`short1`), not a credential. |
| R-06 | Minor | Fixed | Coverage gap restated below with measured values. Build and Test has not run the full-suite coverage check. |
| R-07 | Minor | Fixed | The management-port exclusion is tested at integration level (`SkeletonFlowIT.probesAreServedOnlyOnTheManagementPort`); `unit-test-instructions.md` row changed to match. |
| R-08 | Minor | Open: confirm in staging | `networkPolicy.probeCidr` (default empty) renders an `ipBlock` admitting the node CIDR only when set. Whether kubelet probes pass on the target CNI is not verified here; the chart cannot show it. Staging must confirm the probes pass, and set `probeCidr` if they do not. |

## How to run

Prerequisites: JDK 21, Docker (for Testcontainers and the image build).

```
./mvnw -q test -Dtest='com.travelassistant.identity.*Test,com.travelassistant.chat.*Test,com.travelassistant.platform.*Test,com.travelassistant.llm.*Test'
./mvnw -q verify -Dit.test='com.travelassistant.integration.Skeleton*IT' -Dtest=NONE -DfailIfNoTests=false
./mvnw verify                       # format (Spotless), lint (Checkstyle), all tests
```

Local run (dev profile, fixture accounts; optional LLM provider):

```
export APP_JWT_SECRET=<at least 32 bytes>
export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/travel SPRING_DATASOURCE_USERNAME=travel SPRING_DATASOURCE_PASSWORD=<pw>
export TRAVELLER_PASSWORD=<pw> ADMINISTRATOR_PASSWORD=<pw>
export LLM_PROVIDER=none            # or anthropic | openai | kimi, with <PROVIDER>_API_KEY and <PROVIDER>_MODEL
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

Helm (names the required values; `app.existingSecret` is required outside the dev profile):

```
helm lint deploy/helm/travel-assistant --set app.image.tag=ci --set app.existingSecret=ci-secrets --set ingress.host=ci.example.test --set tls.acmeEmail=ci@example.test
helm template ci deploy/helm/travel-assistant --set app.image.tag=ci --set app.existingSecret=ci-secrets --set ingress.host=ci.example.test --set tls.acmeEmail=ci@example.test --set llm.provider=kimi --set llm.kimi.model=<model>
```

## Provider sources (verified from the provider docs)

| Provider | Endpoint and headers | Reply shape | Source |
|---|---|---|---|
| Anthropic (Claude) | `POST https://api.anthropic.com/v1/messages`; `x-api-key`; `anthropic-version` (the code sends `2023-06-01`; the current docs examples show a newer date, and the header is optional, so the pinned value is kept until it is reviewed) | `content[]` blocks, text in `type: text` | https://docs.anthropic.com/en/api/messages |
| OpenAI | `POST https://api.openai.com/v1/chat/completions`; `Authorization: Bearer`; `max_completion_tokens` (`max_tokens` is deprecated) | `choices[0].message.content` | https://platform.openai.com/docs/api-reference/chat/create |
| Kimi (Moonshot) | `POST https://api.moonshot.ai/v1/chat/completions`; `Authorization: Bearer`; OpenAI-compatible | `choices[0].message.content` | https://platform.kimi.ai/docs (Chat Completion) |

## Verification results

| Run | Result |
|---|---|
| Unit-scoped tests (identity, chat, platform, llm) | 116 run, 0 failures, 0 errors (20 test classes) |
| Integration tests (10: SkeletonFlowIT 8, SkeletonRestartIT 1, SkeletonDatabaseDownIT 1) | 10 run, 0 failures, 0 errors |
| `./mvnw -B verify` (Spotless, Checkstyle, all tests) | BUILD SUCCESS; 0 Checkstyle violations |
| Line coverage, unit tests only (JaCoCo) | identity 81.8%, chat 100.0%, llm 95.7%, platform 77.8% |
| Line coverage, unit and integration (JaCoCo, final `verify` run) | identity 94.9%, chat 100.0%, llm 96.2%, platform 93.5%; overall 94.4% |
| `helm lint` | Passes for defaults, dev and prod with `none`, `anthropic`, `openai` and `kimi` |
| `helm template` | Renders for the same matrix; missing `ingress.host`, missing provider model, unknown provider and prod without `app.existingSecret` fail at render time with a named message |
| `ci.yml` | Parsed as YAML (five jobs); not run on GitHub |
| `scripts/smoke.sh` | Syntax checked only; not run against a live environment |

## Coverage gap (surfaced, not hidden)

- **Unit-only coverage** is 81.8% for `identity`, 100.0% for `chat`, 95.7% for `llm`, and 77.8% for `platform`. The 80% unit-scoped target in `unit-test-instructions.md` is met for `identity`, `chat` and `llm`; `platform` (77.8%) is below it at unit level, and its integration tests cover the rest. The earlier unit-only figures (identity 61.4%, chat 50.0%) are superseded by the tests added for R-06.
- The team floor (80% line coverage, org.md) applies to mvp, enterprise, feature and infra scopes, not classic. Neither the Maven build nor CI enforces a coverage gate; JaCoCo reports only. No threshold was lowered or added.
- **Step 22** is an HTTP-level test that checks the `data-testid` selectors and the CSP. It is not a browser test.
- **Step 14**: the "no write when the database is down" part of the outage requirement is not asserted separately.
- **Step 18 and Step 19**: the pipeline and the cluster behaviour (kubelet probes, R-08) are unverified until they run in GitHub and staging.
- **BR1.12** (password change) has no U1 test; it is U2 work.
- The `prod` profile has no fixture users; the staging and production smoke tests need `SMOKE_USERNAME` and `SMOKE_PASSWORD` from the CI secret store.
- `anthropic-version` is pinned to `2023-06-01`; see the provider sources above.
- No real provider was called. The LLM tests use a local JDK HTTP stub.

## Deviations from the plan

- `conversation_message` has a `message_seq BIGSERIAL` ordering key (not in the plan's column list).
- `Caller` carries `tokenId` and `tokenExpiresAt`; `PurgeOperation` takes a cutoff (now minus 30 days, A-4).
- Problem `type` is `urn:travel-assistant:problem:<code>`. This is a placeholder; the contract does not name a URI.
- JDBC (`JdbcClient`) is used instead of JPA. Jackson 3 is used.
- OpenTelemetry is pinned to 1.16.0 directly (api, sdk, exporter-otlp), not through Boot's starter.
- `RequestLogFilter` is used in place of the planned `RequestLogger` name.
- Management probe paths are permitted by a separate management-port chain in `SecurityConfig` (change request 1, R-03).
- The Maven wrapper was generated with the wrapper plugin, pinned to Maven 3.9.16.
- Build-tooling changes made to get `spotless` and the integration command working:
  - `google-java-format` pinned to 1.28.0 (1.37.0 threw `InvocationTargetException` under Spotless on JDK 21).
  - `.mvn/jvm.config` adds `--add-exports` for javac internals.
  - `surefire.failIfNoSpecifiedTests=false` so the integration-only command with `-Dtest=NONE` does not fail when no unit tests match.
- Step 17 added `.dockerignore`, which was not named in the plan (it keeps `aidlc/`, `target/` and `.git` out of the build context).
- CI's integration step runs Testcontainers on the GitHub runner's Docker daemon, not a PostgreSQL service container.
- Qdrant is disabled in CI (`qdrant.enabled=false`); review R-17 is not in plan Step 19.
- Change request 1 (not in the approved plan steps): an LLM provider layer (`com.travelassistant.llm`), the `app.llm` configuration, and the provider wiring in Helm and CI, as recorded in the plan's "Change request 1" section.
- The Helm chart's dev-profile Secret writes the chosen provider's key; outside dev the key is in the pipeline-created Secret named by `app.existingSecret`. `helm template` cannot see that Secret, so the pipeline's secret step checks that the chosen key is not empty before it applies the Secret.

## Change request 2 (2026-12-25): embedding providers and the coverage gate

### What was built

- `com.travelassistant.embedding`: `EmbeddingClient` (embed, provider, model, dimensions), `OpenAiEmbeddingClient` (default), `VoyageEmbeddingClient`, `AbstractEmbeddingClient` (batching, reply order, dimension check), `EmbeddingHttpTransport` (JDK `HttpClient`, safe logs), `EmbeddingClientFactory` (startup refusals), `EmbeddingCollections` (name and dimension rule), `EmbeddingProvider`, `EmbeddingProperties`, `EmbeddingConfiguration`, `EmbeddingException`, `EmbeddingErrorCode`.
- Configuration `app.embedding` (nested per provider, as `app.llm`): `provider` (`openai` default or `voyage`); per provider `base-url`, `model`, `dimensions` (fixed in configuration), `api-key` (from `OPENAI_API_KEY` or `VOYAGE_API_KEY`), `timeout` (30 s), `batch-size` (100).
- No U1 endpoint embeds anything. The layer is tested in isolation and is used by U4.
- Chart, CI and the coverage gate: C10 to C12 in `code-generation-plan.md`.

### Provider sources (verified 2026-12-25)

| Provider | Endpoint, body and reply | Source |
|---|---|---|
| OpenAI | `POST https://api.openai.com/v1/embeddings`. Body `model`, `input` (a string or an array of up to 2,048), optional `dimensions`. Reply `data[].embedding` with `data[].index`. Bearer key. | https://developers.openai.com/api/reference/resources/embeddings/methods/create.md |
| Voyage AI | `POST https://ai.mongodb.com/v1/embeddings` (Atlas Embedding and Reranking API). Body `model`, `input` (a list of up to 1,000), optional `output_dimension` (256, 512, 1024 default, 2048 for `voyage-4`). Reply `data[].embedding` with `data[].index`. Bearer key. | https://www.mongodb.com/docs/voyageai/tutorials/migrate-to-atlas.md (endpoint table and HTTP example); https://www.mongodb.com/docs/api/doc/atlas-embedding-and-reranking-api/operation/operation-createembedding.md (`output_dimension`) |
| Voyage model choice | The Anthropic guide and the Atlas reference list `voyage-4` as the recommended general-purpose model (1,024 default). `voyage-3.5` is previous generation and is accepted by the factory. | https://platform.claude.com/docs/en/build-with-claude/embeddings (read as Markdown, 2026-12-25) and the Atlas reference above |
| Anthropic | Anthropic offers no embedding model; its guide says so and points to Voyage AI. | https://platform.claude.com/docs/en/build-with-claude/embeddings |
| Kimi (Moonshot) | No embeddings endpoint in the Kimi API Platform index (https://platform.moonshot.ai/docs/llms.txt, checked 2026-12-25). No adapter is built. | same |

Note on the Voyage endpoint: the earlier build targeted `https://api.voyageai.com/v1`. The migration guide names that endpoint as the old one, so the adapter now uses `https://ai.mongodb.com/v1`. The guide tells Voyage platform users to create a model API key in Atlas and switch to the new endpoint. Whether a Voyage platform key still works on the old endpoint was not tested; the adapter does not use the old endpoint.

### Dimension rule and collection rebuild (BR1.17)

- Switching provider or model changes the vector space. Vectors from one cannot be searched with another.
- The collection name carries provider, model and dimension, for example `knowledge_custom__openai__text_embedding_3_small__1536`. A provider or model switch therefore picks another name.
- `EmbeddingCollections.requireStoredDimension` refuses to start when a collection holds another dimension than configured. U4 calls it at startup against the stored collection; U1 has no collection, so the call site is in U4.
- The startup check also refuses at configuration time: a model the provider does not serve, or a dimension it does not serve, stops the application (`EMBEDDING_DIMENSION_MISMATCH` in the message).
- Rebuild rule: when the provider or the model changes, create the new collection (the name changes with it), re-embed the whole corpus with the new provider and model, switch the configuration, and remove the old collection only after the new one serves. Never search one vector space with vectors from another.

### Known gaps (not done in this change request)

- Superseded by change request 3, Change 2: the interface now carries the input type, and the Voyage adapter sends `input_type`. U4 must still pass the right type on every call (see the change request 3 section).
- A real Voyage or OpenAI embedding call was not made: no embedding key was used and no test calls a provider. The request and reply shapes are tested against the local stub and the documented formats.
- Kimi embeddings are not offered (no endpoint).

### Test results

- `./mvnw -B verify` on the final code: 152 unit tests and 10 integration tests pass, format check and lint pass, and the JaCoCo gate reports "All coverage checks have been met."
- Gate failure proof on the combined data: `./mvnw -B verify -Dcoverage.minimum=0.95` exits 1 with `Rule violated for bundle travel-assistant: lines covered ratio is 0.93, but expected minimum is 0.95`. `pom.xml` keeps `coverage.minimum` at 0.80, and the plain `./mvnw -B verify` passes.
- Unit-scoped command in `unit-test-instructions.md` passes.
- Helm matrix: `helm lint` and `helm template` pass for dev and prod, for each chat provider (none, anthropic, openai, kimi) and each embedding provider (openai, voyage): 16 cases. Refusals checked: dev with `voyage` and no `VOYAGE` key; dev with `openai` embeddings and no key; prod without `existingSecret`; `embedding.provider: kimi`.
- Embedding test classes: `OpenAiEmbeddingClientTest` 9, `VoyageEmbeddingClientTest` 8, `EmbeddingClientFactoryTest` 11, `EmbeddingCollectionsTest` 4 (32 tests). Identity malformed-claim tests added to `TokenServiceTest`: 4.

### Coverage (measured 2026-12-25 on the final code)

| Package | Unit only (not gated; target 80%) | Combined unit and integration (gated) |
|---|---|---|
| `identity` | 80.4% | 98.1% |
| `chat` | 100.0% | 100.0% |
| `embedding` | 90.1% | 90.4% |
| `llm` | 95.6% | 95.9% |
| `platform` | 82.3% | 96.1% |
| `shared` | 84.3% | 87.1% |
| Bundle (all packages) | not re-measured | 94.8% |

The gate is measured on the combined data, which includes the integration tests (failsafe appends to the same `jacoco.exec`). The unit-only figures for `identity` and `chat` are also reported against 80%. Before change request 2, unit-only `identity` was 79.4%; the four malformed-claim tests in C9 brought it to 80.4%. No threshold was lowered, and no package or class was excluded.

### Deviations and notes

- Superseded by change request 3, Change 1: the default provider needs `OPENAI_API_KEY` only when OpenAI is the embedding provider. With `EMBEDDING_PROVIDER=voyage`, no OpenAI key is needed. A developer on the default still needs an OpenAI key to start.
- Test counts: `EmbeddingClientFactoryTest` 11 and `OpenAiEmbeddingClientTest` 9, above the 5 to 8 guideline, because each refusal and each error code is a separate requirement.
- Docker Desktop stopped twice during the verification runs (the socket disappeared). The integration tests failed with "Could not find a valid Docker environment" in those runs. The final passing run and the gate-failure proof were run after Docker was restarted and healthy.

## Change request 3 (2026-12-25): key rule and retrieval input type

### Change 1: the embedding key follows the chosen provider

- Rule (BR1.17): only the chosen embedding provider's key is required. With `app.embedding.provider=openai`, `OPENAI_API_KEY` is required. With `voyage`, `VOYAGE_API_KEY` is required, and no OpenAI key is needed.
- Application: `EmbeddingClientFactory` already read only the chosen provider's settings, so no code change was needed. Four tests were added (`EmbeddingClientFactoryTest`, D1) that prove both directions and that no message prints a key.
- Chat rule (BR1.15) is unchanged: the chat provider's key is required only when that provider is chosen. When the chat provider is `openai`, its key is required by the chat rule; the embedding rule adds no second requirement, because both read the same variable and the Secret writes it once.
- Helm (D2, `templates/secret.yaml`, `values.yaml`): `OPENAI_API_KEY` is required when `llm.provider` or `embedding.provider` is `openai`; `VOYAGE_API_KEY` only when `embedding.provider` is `voyage`; `ANTHROPIC_API_KEY` and `KIMI_API_KEY` are now required when their chat provider is chosen (before this change they were written empty). `configmap.yaml` carries model names only, so it follows the rule without change.
- CI (D3, `.github/workflows/ci.yml`): the staging and production key blocks already apply the rule and were not changed. Simulated: the staging block was run with a stub `kubectl`. Eight cases: rendered for chat `none` with `voyage` (only `VOYAGE_API_KEY`), chat `none` with `openai` (only `OPENAI_API_KEY`), and chat `openai` with `voyage` and both keys (each written once); refused for chat `none` with `openai` and an empty OpenAI key, chat `openai` with `voyage` and an empty OpenAI key, chat `anthropic` with `voyage` and an empty Anthropic key (with the Voyage key both set and empty), and chat `none` with `voyage` and an empty Voyage key. A further run, chat `anthropic` with `voyage`, the Anthropic and Voyage keys set and no OpenAI key, rendered `ANTHROPIC_API_KEY` and `VOYAGE_API_KEY` only. The production block is the same text and was not run.

Helm matrix (`helm template`, chart version as in `Chart.yaml`, Helm 4.3.3):

| Profile | Chat | Embedding | Keys supplied | Result |
|---|---|---|---|---|
| dev | none, openai, anthropic, kimi | openai, voyage | all | 8 of 8 render |
| dev | none | openai | OpenAI missing | refused: `secrets.openaiApiKey is required` |
| dev | none | voyage | Voyage missing | refused: `secrets.voyageApiKey is required` |
| dev | none | voyage | OpenAI missing | renders; `OPENAI_API_KEY` not written |
| dev | openai | voyage | OpenAI missing | refused: `secrets.openaiApiKey is required` |
| dev | anthropic | voyage | Anthropic missing | refused: `secrets.anthropicApiKey is required` |
| dev | anthropic | voyage | OpenAI missing, Anthropic and Voyage supplied | renders; `OPENAI_API_KEY` not written |
| dev | kimi | openai | Kimi missing | refused: `secrets.kimiApiKey is required` |
| dev | openai | openai | OpenAI missing | refused: `secrets.openaiApiKey is required` |
| prod | none, openai, anthropic, kimi | openai, voyage | `app.existingSecret` set | 8 of 8 render; the chart writes no Secret in prod |
| prod | any | any | `app.existingSecret` not set | refused by the existing rule (`app.existingSecret is required outside the dev profile`) |

`helm lint` passes with the CI arguments and with the dev values and the OpenAI key. In prod the chart cannot see the keys in an existing Secret, so the CI key check (above) is the check that refuses a missing key there.

### Change 2: every embedding call names its input type

- New type (D4): `EmbeddingInputType` with `DOCUMENT` (wire value `document`) and `QUERY` (`query`). `EmbeddingClient.embed(List<String>, EmbeddingInputType)` is the only embed method, so a call without a type does not compile; a null type is refused before any call. The single-argument call was removed; no caller in the main code used it (U4 is not built).
- Voyage (`VoyageEmbeddingClient`): sends `input_type` with the value `document` or `query` in the request body. Source: Voyage's embeddings documentation, `https://docs.voyageai.com/docs/embeddings` (checked 2026-12-25), which lists `input_type` with the options `None`, `query` and `document`, and states that the query and document prompts are prepended by Voyage for retrieval. The embeddings REST example in the same page uses `"input_type": "document"`.
- OpenAI (`OpenAiEmbeddingClient`): ignores the type and sends no `input_type` field. Source: `https://platform.openai.com/docs/api-reference/embeddings/create` (checked 2026-12-25): the request body lists `input`, `model`, `dimensions`, `encoding_format` and `user`, with no input-type field. Sending an unknown field could be refused, so the adapter does not send one. A retrieval contract that depends on the distinction needs a provider that takes it (Voyage).
- Logging: the transport logs provider, model, count, outcome and duration; it does not log the input type or the texts. Logging the type is allowed by BR1.18 but was not added, to keep the log line unchanged.
- Tests (D5): Voyage body carries `input_type` `document` for DOCUMENT and `query` for QUERY; OpenAI body carries no `input_type` for either; the interface offers only the typed call (reflection test) and the typed call compiles through the interface; a null type is refused. Test counts: `EmbeddingInputTypeTest` 4, `VoyageEmbeddingClientTest` 10, `OpenAiEmbeddingClientTest` 11.
- Rule: BR1.18 now says every embedding call names DOCUMENT or QUERY, and that U4 must pass DOCUMENT on every stored chunk and QUERY on every question. Recorded in `requirements.md` (CR3.2), `open-items.md` row 13, and the PRD.

### Verification (final code, 2026-12-25)

- `./mvnw -B verify`: passes. Spotless and Checkstyle report 0 violations, 164 unit tests and 10 integration tests pass, and the JaCoCo gate at 0.80 is met.
- Unit-scoped command (`unit-test-instructions.md`): passes.
- Integration-scoped command: 10 tests pass.
- Embedding package: 40 tests pass (factory 15, collections 4, input type 4, OpenAI 11, Voyage 10).

Coverage, measured on the final code:

| Package | Unit only | Combined (gate data) |
|---|---|---|
| bundle | 87.4% | 93.9% |
| identity | 84.3% | 97.5% |
| chat | 100.0% | 100.0% |
| llm | 95.7% | 96.2% |
| embedding | 89.0% | 89.5% |
| platform | 77.8% | 93.5% |
| shared | 78.7% | 83.0% |

### Not verified in this change request

- No real provider was called. Voyage and OpenAI were checked against their documentation, and the request shapes are tested against a local stub.
- No GitHub Actions run was made. The CI key block was simulated locally.
- The Helm prod rule is enforced by CI, not by the chart, because the chart cannot read an existing Secret.
- Unit-only `platform` is 77.8%, below 80%. The change request 2 note gave 82.3%; this run does not reproduce that figure, and the cause was not investigated. The combined figure is above the gate.

### Traceability fix

- `traceability.json` had a duplicate `BR1.14` key in `rule_coverage`; one copy was removed. Its content was unchanged.

## Workspace notes

- Application code is at the workspace root. Nothing was written under `aidlc/` except the records in this folder, the functional-design and infrastructure documents named in the change request, and the plan's ticked boxes.
- Person-owned files were not changed: `.gitattributes`, `.gitignore`, `AGENTS.md`, `opencode.json`, `springai-travel-assistant-spec.md`.
- No git operations were run. The repository is not a git repository.
