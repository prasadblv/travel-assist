# Code Generation Plan: U1 Walking Skeleton

> Unit: `u1-walking-skeleton` (Bolt B1). Built from `functional-design/` (functional-spec, rules, entities), `nfr-requirements/`, `nfr-design/`, `infrastructure-design/`, and `inception/contract-design/contract-summary.md`. Methodology: test-after, per `team.md` (Testing Posture). Scope: classic.

## Summary

- Builds: the walking skeleton: sign-in, token check, sign-out, the fixed chat reply, storage of users, tokens and conversations, startup checks, probes, and the Helm and CI wiring for them.
- Touches: `pom.xml`, `src/main/java/com/travelassistant/**`, `src/main/resources/**`, `src/test/java/com/travelassistant/**`, `Dockerfile`, `.github/workflows/**`, `deploy/helm/travel-assistant/` (chart fixes from infrastructure design).
- Tests: about 30 tests (unit and integration), covering each requirement in the skeleton's stories and each rule BR1.1 to BR1.14 and BR6.1 to BR6.3.
- Adds: 4 data-model elements no upstream artifact names: `conversation_message` table and its two indexes; see Assumptions.

## Testing Contract

```json
{
  "version": 1,
  "methodology": "test-after",
  "source": "team",
  "ordering": "Implement each testable layer, then write and run that layer's tests.",
  "scope": "classic",
  "test_strategy": "standard",
  "project_type": "greenfield",
  "applicable_notes": [
    {
      "layer": "org",
      "text": "We treat tests as a first-class deliverable in every Bolt. The specific\nmethodology (TDD, BDD, ATDD, or classic test-after) is affirmed at\npractices-discovery and recorded in `team.md` under this heading with explicit\n`Methodology` and `Ordering` fields; Code Generation resolves those fields\nindependently from coverage, tooling, and scope notes.\n\nWhen no posture has been affirmed, our default per scope is:\n- **Methodology**: test-after\n- **Ordering**: implement each applicable testable layer, then write and run\n  that layer's tests.\n- `mvp`, `enterprise`, `feature`, `infra` add an 80% line-coverage\n  floor and CI execution before merge.\n- `bugfix`, `security-patch` add a targeted regression for the specific\n  bug/vulnerability and require the existing suite to remain green.\n- `express` uses the Minimal strategy: requirement-driven unit tests (one per\n  requirement, with a happy-path floor per component); existing tests remain\n  green.\n- `poc`, `refactor`, `workshop`, `classic` add no extra new-test floor and require the\n  existing suite to remain green.\n\nThe active `Test Strategy` still applies in every scope and determines test\nvolume/types. Scope floors are additive; they never reduce or replace the\nselected strategy.\n\nBuild and Test verifies defined coverage floors and affirmed quality targets;\nthey may not be weakened to make a step pass.\n\nAffirm a stricter posture in `team.md` if the team commits to one."
    },
    {
      "layer": "team",
      "text": "- **Methodology**: test-after\n- **Methodology evidence**: Affirmed by the human in the interview (Q3): test-after was accepted as the suggested default.\n- **Ordering**: Implement each testable layer, then write and run that layer's tests.\n- Coverage and tooling notes: the scope coverage floors from org.md (80% line coverage for mvp, enterprise, feature, and infra scopes, with CI execution before merge) still apply. Coverage floors may not be weakened to make a step pass."
    }
  ],
  "obligations": {
    "strategy": "standard",
    "strategy_volume": [
      "Five to eight tests per component.",
      "Unit tests plus integration tests for key boundaries.",
      "Add E2E, performance, or security tests when requirements demand them."
    ],
    "scope_floor": [
      "Keep the existing test suite green.",
      "This scope adds no extra new-test floor beyond the selected test strategy."
    ],
    "combination_rule": "Apply every selected-strategy obligation and every scope-floor obligation; neither replaces the other, and a targeted scope regression may add the narrowest necessary test type beyond the strategy default."
  },
  "plan_profile": {
    "methodology": "test-after",
    "runner_step": "Bootstrap the minimal test runner/configuration and record the exact unit-scoped command.",
    "runner_ready_before_first_test": true,
    "testable_layers": [
      "Data model / database behavior",
      "Repository / data access",
      "Business logic",
      "API / endpoint",
      "Frontend behavior"
    ],
    "steps": [
      "Project structure and production configuration skeleton.",
      "Bootstrap the minimal test runner/configuration and record the exact unit-scoped command.",
      "Data model / database behavior - implement.",
      "Data model / database behavior - write and run its tests after implementation.",
      "Repository / data access - implement.",
      "Repository / data access - write and run its tests after implementation.",
      "Business logic - implement.",
      "Business logic - write and run its tests after implementation.",
      "API / endpoint - implement.",
      "API / endpoint - write and run its tests after implementation.",
      "Frontend behavior - implement.",
      "Frontend behavior - write and run its tests after implementation.",
      "Environment/build configuration.",
      "Documentation and traceability."
    ]
  },
  "input_sha256": "sha256:73549ba0661a2bd952804987ccd03fa64760c8f151e04a4214a37a90c6ee172d",
  "contract_sha256": "sha256:4465874ef614cafc200a2b8a4b4c9bccf94711c6b0f9bf5e32d37ab6e3e5fe52"
}
```

## Steps

- [x] Step 1: Maven project, parent Spring Boot 4.1.x, Java 21, dependencies, Spotless and Checkstyle configuration (`pom.xml`, `checkstyle.xml`). Test configuration: JUnit 5, Testcontainers. Story: US1.2, NFR2.13 (formatter and linter).
- [x] Step 2: Application entry point and configuration (`application.yml`, profiles `dev` and `prod`, management port 8081, `MANAGEMENT_SERVER_PORT`). Traces to NFR5.x, R1.5, NFR15 (config from environment). Story: US1.2.
- [x] Step 3: Database migrations with Flyway (`V1__skeleton.sql`). Adds the data-model elements named by the design:
  - `app_user` (userId, username, email, passwordHash, role, createdAt; unique username and email). Requirement: FR1.2, FR1.3, BR1.1.
  - `token_revocation` (tokenId, revokedAt, expiresAt). Requirement: BR1.7, BR1.8, A-6.
  - `conversation` (conversationId, ownerUserId, createdAt) and `conversation_message` (conversationId, role, text, sentAt). Requirement: BR6.2, BR6.3, Q5 A. The message table holds the list in `entities.md`; it is named because the conversation's messages list cannot be stored otherwise.
  - Index on `token_revocation.expiresAt` (for the purge, R1.4); index on `conversation.ownerUserId` (for owner checks, BR6.3).
- [x] Step 4: User entity, repository, and the user store (`identity/User`, `UserRepository`, `UserStore`). Password rule validator shared by fixtures and later U2 (BR1.14, S1.11). BCrypt cost 12 (S1.12). Story: US1.2.
- [x] Step 5: Token service (`identity/TokenService`): issue (60-minute expiry, BR1.2), validate (signature, expiry with 60-second skew, revocation, BR1.4, BR1.11), revoke (BR1.7), signing key from environment (BR1.11), fail closed with 503 when revocation lookup cannot complete (BR1.13). Traces to contract C5.
- [x] Step 6: Token filter (Spring Security): reads Bearer token on every request except `/api/v1/login` and the management port; builds `Caller` (BR1.5, BR1.6). Errors: 401 TOKEN_MISSING, 401 TOKEN_INVALID.
- [x] Step 7: Login endpoint `POST /api/v1/login` (Workflow 1): BCrypt check, 200 token, 401 CREDENTIALS_INVALID with no hint (BR1.3). Traces to contract C1 and FR1.2.
- [x] Step 8: Logout endpoint `POST /api/v1/logout` (Workflow 3): inserts into `token_revocation`, 204. Traces to BR1.7.
- [x] Step 9: Conversation store and chat endpoint `POST /api/v1/chat/messages` (Workflow 4): empty message refused (400 VALIDATION_FAILED), conversationId ownership (404 NOT_FOUND, 403 NOT_OWNER, BR6.3), fixed reply "Planning will arrive in a later release." (BR6.2). Traces to contract C12 (table handover to U3 at B5).
- [x] Step 10: Web pages: sign-in page and minimal chat page at `/chat` (BR6.1, BR6.2). Token in page memory only (Q2 A); text-only rendering of messages; inline scripts forbidden by the content security policy; escaped output (security-design, XSS note). Add `data-testid` attributes to every interactive element.
- [x] Step 11: Error handler mapping refusals to RFC 9457 Problem Details with the stable codes (S1.4, contract error model).
- [x] Step 12: Startup checks (`platform/StartupChecks`): refuses to start without the signing key; in `dev` creates TRAVELLER and ADMINISTRATOR fixtures from environment passwords and checks them against the password rule (BR1.10, BR1.14). Traces to S1.6.
- [x] Step 13: Purge scheduler (`platform/PurgeScheduler`): daily; takes a PostgreSQL advisory lock; deletes expired `token_revocation` rows (BR1.8); calls registered purge operations (C9); failures logged (R1.4).
- [x] Step 14: Database failure handling (BR1.13): writes and revocation lookups that fail because the database is unreachable roll back and return 503 DATABASE_UNAVAILABLE.
- [x] Step 15: Observability (`platform/RequestLogger`, OpenTelemetry setup): one JSON log line per request (trace id, route, status, duration; no token, password or message text, O1.2); metric `travel-agent.request.duration` per route (O1.3); `travel-agent.tool.called` defined (O1.4); sign-in failure reason code (O1.5). Traces for every request (O1.1, NFR12).
- [x] Step 16: Management endpoints on port 8081: liveness and readiness (`/actuator/health/liveness`, `/actuator/health/readiness`); readiness fails when the database is unreachable (R1.5).
- [x] Step 17: Dockerfile (multi-stage, Java 21 runtime, non-root user, health via management port). Traces to infrastructure design (image).
- [x] Step 18: CI workflow (`.github/workflows/ci.yml`): format check, lint, unit and integration tests, Helm lint and `helm template` with the required values, image build. Staging deploy on merge to `main` and manual production approval per `cicd-pipeline.md`. The 80% coverage floor is a team rule (org.md), not part of the classic scope; Build and Test reports it.
- [x] Step 19: Helm chart fixes from infrastructure design review: replica count to match the spec (R-19), namespace step (R-20), OTLP endpoint default documented (R-22), PostgreSQL NetworkPolicy (R-23), required host and ACME email (R-24).
- [x] Step 20: Unit tests per component (test-after, Steps 4 to 15). Requirement-driven: one test per requirement, plus happy-path and edge cases for each rule BR1.1 to BR1.14.
- [x] Step 21: Integration tests with Testcontainers PostgreSQL 15: sign-in, protected call, sign-out and the revoked token refused, chat exchange, owner check, database down gives 503 and no write, purge idempotent, restart keeps users and conversations with an unchanged key.
- [x] Step 22: Web test: sign-in and chat page smoke test (`data-testid` selectors), after the pages exist.
- [x] Step 23: `code-summary.md` (what was built, how to run it) and `traceability.json` for this stage.

## Traceability (story to step)

| Story or rule | Steps |
|---|---|
| US1.2 sign-in and sign-out | 4, 5, 7, 8, 10, 22 |
| US1.3 protected endpoints | 5, 6, 21 |
| US1.4 storage (skeleton part) | 3, 4, 13, 21 |
| US6.1 sign-in page | 10 |
| US6.2 minimal chat | 9, 10, 21 |
| BR1.1 to BR1.14 | 3, 4, 5, 6, 7, 8, 9, 12, 13, 14 |
| NFR12, NFR14 (two metrics), O1.1 to O1.5 | 15 |
| R1.5, S1.8, NFR13 | 2, 16, 17, 18 |

## Assumptions

- Package name `com.travelassistant` is a developer choice; no requirement names it.
- Spring Boot 4.1.x dependency versions are pinned in `pom.xml` at Step 1 (requirements name the minor line only).
- Conversation messages are stored in `conversation_message`; no requirement names a message table. It is needed because messages are a list of rows.

## Change request 1 (2026-12-25)

> Added after code generation review R-01 to R-08 (`reviews/code-generation/units/u1-walking-skeleton/5f3c16a3f87d9c3e/1.json`) and a person's request for a multi-provider LLM service layer. The approved steps 1 to 23 above are unchanged. Each step below is ticked when finished; the traceability is in `traceability.json` (steps A1 to B6).

Part A: review findings.

- [x] A1: CI image push on every non-PR event, and manual production runs only from `main` (R-01). `.github/workflows/ci.yml`. Traces to NFR13, cicd-pipeline.md.
- [x] A2: Public routes named in BR1.5 and S1.2, matching `SecurityConfig.PUBLIC_PATHS` (R-02). `functional-design/rules.md`, `nfr-requirements/security-requirements.md`, `identity/SecurityConfig.java`.
- [x] A3: Management-port probe chain; no probe permit on the application port (R-03). `identity/SecurityConfig.java`. Test: `SkeletonFlowIT.probesAndPublicPagesAreServed`, `SkeletonFlowIT.probesAreServedOnlyOnTheManagementPort`.
- [x] A4: `rule_coverage` for BR1.1 to BR1.16 in `traceability.json`; BR1.9 test `AuthControllerTest.repeatedWrongPasswordsDoNotLockTheAccount`; BR1.12 recorded as not applicable (R-04).
- [x] A5: Test credentials moved to `src/test/resources/application-test.yml`, read by `TestSecrets` (R-05). Updated `AuthControllerTest`, `StartupChecksTest`, `SkeletonFlowIT`, `SkeletonDatabaseDownIT`, `SkeletonRestartIT`.
- [x] A6: Stores take `JdbcClient`; unit tests `JdbcUserStoreTest`, `JdbcTokenRevocationStoreTest`, `JdbcConversationStoreTest`, `CallerAuthenticationTest`; coverage gap restated with measured values (R-06).
- [x] A7: Management-port exclusion tested at integration level (`SkeletonFlowIT.probesAreServedOnlyOnTheManagementPort`); unit-test-instructions row changed to match (R-07).
- [x] A8: `networkPolicy.probeCidr` (empty default) and corrected comment; staging must confirm the probe path (R-08). `deploy/helm/travel-assistant/templates/networkpolicy.yaml`, `values.yaml`.

Part B: multi-provider LLM service layer (`com.travelassistant.llm`). Provider endpoints verified from the provider docs; sources in `code-summary.md`.

- [x] B1: Core types and configuration: `LlmRole`, `LlmMessage`, `LlmRequest`, `LlmClient`, `LlmErrorCode`, `LlmException`, `LlmProvider`, `LlmProperties` (key redacted in `toString`), `LlmConfiguration`; `app.llm` block in `application.yml`. Tests: `LlmRequestTest`. Rules BR1.15.
- [x] B2: Shared HTTP transport (`LlmHttpTransport`, JDK `HttpClient`, error mapping, safe logging), JSON helpers (`LlmJson`), and the Anthropic adapter (`AnthropicLlmClient`, Messages API). Tests: `AnthropicLlmClientTest` (7). Rule BR1.16.
- [x] B3: OpenAI adapter over the shared Chat Completions base (`OpenAiCompatibleLlmClient`, `OpenAiLlmClient`). Tests: `OpenAiLlmClientTest` (7), including the log-redaction test. Rule BR1.16.
- [x] B4: Kimi adapter (`KimiLlmClient`), OpenAI wire format with its own base URL and key. Tests: `KimiLlmClientTest` (6). Rule BR1.16.
- [x] B5: Provider selection and startup validation (`LlmClientFactory`); default `none` builds no adapter; unknown provider or missing key, model, URL, timeout or limit stops startup. Tests: `LlmClientFactoryTest` (9). Rule BR1.15.
- [x] B6: Provider wiring and documents: CI secret step per provider (empty key fails), Helm `llm` values, ConfigMap (`LLM_PROVIDER` and model names), Secret (chosen provider's key in dev); `secret.yaml`, `configmap.yaml`, `_helpers.tpl`; documents updated (rules, functional spec, security and infrastructure documents, requirements "Change requests", open item 13, PRD sections 4.2, 6, 8, 10). Helm lint and template verified for dev and prod with none, anthropic, openai and kimi.

Decisions taken in this change request:

- The probe permit is a separate chain on the management port, not a removal of matchers (A3). The first integration run showed the management port was refused with 401 without it.
- The LLM HTTP client is the JDK `HttpClient`, so no dependency was added. The tests use a JDK `HttpServer` stub.
- The Helm chart does not check provider keys against an existing Secret (`helm template` cannot see it); the pipeline checks that the chosen key is not empty.
- OpenAI embeddings for U4 still need a key: open item 13. Change request 2 (below) makes the embedding provider configurable and updates open item 13.

## Change request 2 (2026-12-25): embedding provider layer and 80% build threshold

> Added on the person's request, after change request 1. Steps 1 to 23 and change request 1 are unchanged. Each step is ticked when finished. Traceability: `traceability.json` (steps C1 to C13).

Part A: embedding provider layer (`com.travelassistant.embedding`).

- [x] C1: Core types and configuration: `EmbeddingClient`, `EmbeddingProvider` (openai default, voyage), `EmbeddingErrorCode`, `EmbeddingException`, `EmbeddingProperties` (key redacted in `toString`), `EmbeddingConfiguration`; `app.embedding` block in `application.yml`. Tests: covered by C6 and C7. Rule BR1.17.
- [x] C2: Shared transport and batching: `EmbeddingHttpTransport` (JDK `HttpClient`, error mapping, safe logging), `AbstractEmbeddingClient` (batches, vectors in input order by `index`, dimension check per vector). Tests: `OpenAiEmbeddingClientTest`, `VoyageEmbeddingClientTest`. Rule BR1.18.
- [x] C3: OpenAI adapter, `OpenAiEmbeddingClient` (`POST /v1/embeddings`, `dimensions`). Tests: `OpenAiEmbeddingClientTest` (9). Rule BR1.18.
- [x] C4: Voyage adapter, `VoyageEmbeddingClient` (`POST https://ai.mongodb.com/v1/embeddings`, `output_dimension`, model `voyage-4`). Tests: `VoyageEmbeddingClientTest` (8). Rule BR1.18.
- [x] C5: Kimi embeddings: not implemented. Kimi's published API index lists no embeddings endpoint (checked 2026-12-25), so no adapter is invented. Recorded in `code-summary.md`.
- [x] C6: Factory and startup refusals, `EmbeddingClientFactory`: unknown provider, missing key (names the variable, never the value), a model the provider does not serve, a dimension the model does not serve (`EMBEDDING_DIMENSION_MISMATCH`), a relative base URL, a non-positive timeout, a batch size outside 1 to 1,000. Tests: `EmbeddingClientFactoryTest` (11). Rule BR1.17.
- [x] C7: Collection naming and the dimension refusal, `EmbeddingCollections`: the name carries provider, model and dimension; a stored dimension that differs refuses start. Tests: `EmbeddingCollectionsTest` (4). Rule BR1.17.
- [x] C8: Test support: `EmbeddingStubProvider` (JDK `HttpServer`, queued replies); fake embedding key in `application-test.yml` (`test.credentials.embedding-api-key`).
- [x] C9: Identity coverage: four malformed-claim refusals in `TokenServiceTest` (no expiry, no token id, a subject that is not a UUID, an unknown role). Brings unit-only `identity` from 79.4% to 80.4%, the unit-scoped target in `unit-test-instructions.md`.

Part B: Helm chart and CI.

- [x] C10: Chart: `embedding.provider` (openai or voyage) and `embedding.<provider>.model` in `values.yaml`; `secrets.voyageApiKey`; `secret.yaml` writes each key once (`OPENAI_API_KEY` serves chat and embeddings), makes the chosen embedding key required when the chart creates the Secret, and rejects any other embedding provider; `configmap.yaml` carries `EMBEDDING_PROVIDER` and the model names, never keys.
- [x] C11: CI: the staging and production key steps check the chat provider's key and the embedding provider's key, each written once; the unit-scoped command includes `com.travelassistant.embedding.*Test`.

Part C: coverage gate.

- [x] C12: JaCoCo `check` bound to `verify` in `pom.xml`: a BUNDLE rule and a PACKAGE rule for `com.travelassistant.identity` and `com.travelassistant.chat`, both LINE COVEREDRATIO with minimum `${coverage.minimum}` = 0.80, measured on the combined unit and integration data. No package is excluded.

Part D: documents.

- [x] C13: the documents named in change request 2 (requirements, open items, rules, functional specification, infrastructure, CI/CD, security design, PRD, traceability, source manifest, code summary, unit-test instructions).

Decisions taken in this change request:

- The default embedding provider is OpenAI, so the application refuses to start without `OPENAI_API_KEY` in every profile, including when the chat provider is `none`. This is the requested behaviour; a developer needs a key to run the application locally.
- Embedding settings are nested per provider (`app.embedding.openai.*`, `app.embedding.voyage.*`), as `app.llm` is, so each key comes from its own variable. One shared `api-key` cannot be bound to `OPENAI_API_KEY` or `VOYAGE_API_KEY` depending on the provider.
- The Voyage endpoint is `https://ai.mongodb.com/v1`. The old `api.voyageai.com` endpoint is replaced by the Atlas Embedding and Reranking API (Voyage's migration guide, checked 2026-12-25). The model is `voyage-4` (current recommended; 1,024 default), and `voyage-3.5` is also accepted by the factory as previous generation.
- Model and dimension are fixed per provider in configuration: `text-embedding-3-small` at 1,536 for OpenAI, `voyage-4` at 1,024 for Voyage.
- No Kimi embedding adapter: no embeddings endpoint in Kimi's published documentation.
- The dimension check against a stored collection takes effect in U4: U1 has no collection. `EmbeddingCollections.requireStoredDimension` is implemented and tested; U4 calls it at startup.
- Test counts: `EmbeddingClientFactoryTest` has 11 tests and `OpenAiEmbeddingClientTest` 9, above the 5 to 8 guideline, because each startup refusal and each error code is a separate requirement.
- The coverage floor is the property `coverage.minimum` (0.80) in `pom.xml`. CI does not override it.
- Voyage retrieval guidance recommends an `input_type` (document or query). The embedding interface does not send it yet; this is recorded as a gap for U4 in `code-summary.md` and open item 13.

## Change request 3 (2026-12-25): key rule and retrieval input type

> Added on the person's request, after change request 2, under the plan-approval fence that is off for this build. Steps 1 to 23 and change requests 1 and 2 are unchanged in text. Each step is ticked when its code, tests and documents are done. Traceability: `traceability.json` (steps D1 to D6). Application source paths: `source-manifest.json`.

Change 1: the embedding key follows the chosen provider (D1 to D3).

- [x] D1: Startup side, `EmbeddingClientFactory` (checked; no change, it already reads only the chosen provider's settings) and four tests in `EmbeddingClientFactoryTest`: `voyage` starts with no OpenAI key; `openai` starts with no Voyage key; `voyage` with no Voyage key is refused naming `VOYAGE_API_KEY`; `openai` with no OpenAI key is refused naming `OPENAI_API_KEY`. No refusal prints the key. Rule BR1.17.
- [x] D2: Helm, `deploy/helm/travel-assistant/templates/secret.yaml` and `values.yaml`: `OPENAI_API_KEY` required when `llm.provider` or `embedding.provider` is `openai`; `VOYAGE_API_KEY` only when `embedding.provider` is `voyage`; `ANTHROPIC_API_KEY` and `KIMI_API_KEY` required when their chat provider is chosen. Checked with `helm lint` and `helm template` for dev and prod across chat `none`, `openai`, `anthropic`, `kimi` and embedding `openai`, `voyage`, including the refused cases (`code-summary.md`, change request 3). Rules BR1.15, BR1.17.
- [x] D3: CI, `.github/workflows/ci.yml`: the staging and production key blocks already apply the rule and were checked, not changed; the staging block was simulated over eight cases with a stub `kubectl` and no provider was called. Rules BR1.15, BR1.17.

Change 2: every embedding call names its input type (D4 and D5).

- [x] D4: `EmbeddingInputType` (new: `DOCUMENT` = `document`, `QUERY` = `query`); `EmbeddingClient.embed(List<String>, EmbeddingInputType)` replaces the single-argument call; `AbstractEmbeddingClient` refuses a null type and adds the input-type hook; `VoyageEmbeddingClient` sends `input_type`; `OpenAiEmbeddingClient` sends none. Sources: `docs.voyageai.com/docs/embeddings` and `platform.openai.com/docs/api-reference/embeddings/create` (both checked 2026-12-25). Rule BR1.18.
- [x] D5: Tests: `VoyageEmbeddingClientTest` (document and query `input_type`), `OpenAiEmbeddingClientTest` (no `input_type` for either value), `EmbeddingInputTypeTest` (new: wire values, the typed interface, a null type refused). Existing call sites in the embedding tests pass a type. Rule BR1.18.

Documents (D6).

- [x] D6: `unit-test-instructions.md` (new tests and commands, measured coverage), `code-summary.md` (the key rule, the input type, the sources, the Helm and CI results, what was not verified), `traceability.json`, `source-manifest.json`, `functional-design/rules.md` (BR1.17 key rule, BR1.18 input type, rules summary), `functional-design/functional-spec.md`, `infrastructure-design/infrastructure-specification.md` and `cicd-pipeline.md`, `nfr-design/security-design.md`, `inception/open-items.md` (row 13), `inception/requirements-analysis/requirements.md` (dated entry CR3.1 and CR3.2; approved text not edited), `aidlc/prd/springai-travel-assistant-prd.md`.

Decisions taken in this change request:

- Supersedes the decision above that the application refuses to start without `OPENAI_API_KEY` in every profile. Now only the chosen embedding provider's key is required; with `voyage` no OpenAI key is needed. The chat rule is unchanged.
- Supersedes the note above that Voyage does not receive `input_type`. Voyage now receives it; OpenAI does not, because its endpoint has no such field.
- Helm now requires the chat provider's own key (`ANTHROPIC_API_KEY` or `KIMI_API_KEY`) when that provider is chosen. Before this change the chart wrote those keys empty. This follows the chat rule in change request 1.
- The input type is not written to the log, so the log line is unchanged. BR1.18 permits logging it, and it can be added later without changing the contract.
- U4 must pass `DOCUMENT` on every stored chunk and `QUERY` on every question; the type is part of the retrieval contract (requirements CR3.2, open item 13).
- Not verified: no real provider call, no GitHub Actions run (the CI block was simulated locally), and in prod the chart cannot check a key in an existing Secret; the CI check does that.
