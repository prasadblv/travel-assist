# Unit Test Instructions: U3 Planning

> Unit: `u3-planning` (Bolt B3). Methodology: test-after (`team.md`). Standard test strategy; `classic` scope (no extra new-test floor beyond Standard, existing suite stays green). U3 additionally enforces the 80% JaCoCo line-coverage floor for `com.travelassistant.planning` and `com.travelassistant.chat`.

## Prerequisites
- JDK 21 or newer and Maven wrapper `./mvnw`.
- A running Docker daemon (integration tests use Testcontainers `postgres:15` and, for U4's pre-existing `KnowledgeFlowIT`, `qdrant/qdrant:v1.15.1`).
- No H2 or other in-memory database is used. No paid LLM or external API calls are made by tests (default `app.llm.provider` is `none`; external sources are disabled; planning ITs point `app.embedding.openai.base-url` at local closed port `http://127.0.0.1:1` to exercise graceful knowledge degradation offline). Test passwords and fake keys are read from `src/test/resources/application-test.yml` via `com.travelassistant.TestSecrets`.

## Canonical command (unit-scoped and coverage gate)
`./mvnw -B verify`

This runs:
1. Surefire unit tests (`*Test`), including `com.travelassistant.planning` and `com.travelassistant.chat`.
2. Failsafe integration tests (`*IT`), including U3's five IT classes and all pre-existing U1/U2/U4 integration tests.
3. JaCoCo combined report and `coverage-gate` check (line coverage `COVEREDRATIO` >= `${coverage.minimum}` = `0.80`).
4. Spotless (`google-java-format`, `check`) and Checkstyle (`checkstyle.xml`, `failOnViolation=true`, test sources included).

To format before running, run `./mvnw -q -B spotless:apply` once.

## Optional faster targeted runs
- Unit tests for U3 planning and chat packages only (verified):
  `./mvnw -B test -Dtest='com.travelassistant.planning.*Test,com.travelassistant.chat.*Test'` — runs **70** unit tests (planning unit tests, `ChatServiceTest`, `ChatControllerTest`, `JdbcConversationStoreTest`).
- Integration tests for U3 only (`surefire.failIfNoSpecifiedTests=false` in `pom.xml` supports `-Dtest=NONE`):
  `./mvnw -B verify -Dtest=NONE -Dit.test='PlanIT,ConversationIT,TokenIT,PurgeIT,OwnershipIT'` — runs **10** integration tests (the 10 new U3 ITs).

## Test components (all present on disk)
### Unit tests
Planning package unit tests (45):
- `src/test/java/com/travelassistant/planning/TripValidatorTest.java` (6): trip field, date range, max days, length, rating 1..5/default 4, message and query rules (BR2.2, BR2.12).
- `src/test/java/com/travelassistant/planning/TripMessageParserTest.java` (6): plain-language travel intent detection, destination (incl. multi-word, month exclusion), explicit ISO dates, duration (`3-day`, `5 days`) and default 3-day trip, destination-less travel message, bounded constraints.
- `src/test/java/com/travelassistant/planning/PlanningValueObjectsTest.java` (4): `PlanningProperties` startup guards, `PlanningErrors` codes/HTTP statuses, `PlanDetails.of` day numbering and `"none found"` defaults, DTO records.
- `src/test/java/com/travelassistant/planning/SectionGathererTest.java` (6): parallel C7/C8 gathering, independent failure handling (BR2.11), knowledge failure -> `knowledgeUnavailable` (AC2.2.2), timeout section, query text + destination (BR2.10), null-section guard.
- `src/test/java/com/travelassistant/planning/PlanNarratorTest.java` (6): plain narrative branches with/without model, chat reply with history, plan narration with prior conversation messages in `LlmRequest` before facts (BR2.3), model timeout/unavailable/rejected mapped to `LLM_TIMEOUT`/`LLM_UNAVAILABLE`/`LLM_REJECTED`.
- `src/test/java/com/travelassistant/planning/PlanServiceTest.java` (9): create/save draft, model failure saves nothing, history passed to gatherer/narrator (BR2.3), knowledge museum names merged into `attractions` section (AC2.2.1), owner 403/404 checks, list/search cursor paging and invalid cursor/limit, update merge and validation, delete.
- `src/test/java/com/travelassistant/planning/ConversationQueryServiceTest.java` (3): owner-only conversation detail with messages, 403/404 cases, paged list cursor.
- `src/test/java/com/travelassistant/planning/PlanningPurgeOperationTest.java` (2): batch-size/cutoff guards and JDBC purge scope flow.
- `src/test/java/com/travelassistant/planning/PlanningControllersTest.java` (3): standalone MockMvc route mapping and Problem Details for `PlanController` and `ConversationController`.

Chat package unit tests (25 total including `JdbcConversationStoreTest`; 45 planning + 25 chat = 70 in the targeted run):
- `src/test/java/com/travelassistant/chat/ChatServiceTest.java` (9): plain chat with history, `trip` plan generation and assistant `planId` link, contract-shaped plain-language message without `trip` generating a plan with history (R-09), `trip` and plain-text BR2.2 ask-once then `NO_DESTINATION`, default user text with explicit rating, 403/404/400 refusals, null request.
- `src/test/java/com/travelassistant/chat/ChatControllerTest.java` (3): `POST /api/v1/chat/messages` chat reply, plain-language `{ "message": "Plan a 3-day trip to Kyoto" }` returning non-null `plan` without `trip` field, blank message 400.
- `src/test/java/com/travelassistant/chat/JdbcConversationStoreTest.java` (13, pre-existing): JDBC conversation store mapping, RLS scope calls, and message helpers.

### Integration tests (Testcontainers PostgreSQL 15, real HTTP, real SQL — 10 new U3 ITs)
- `src/test/java/com/travelassistant/planning/PlanIT.java` (3): `trip`-body chat plan creation/persistence and CRUD/search/status/available; direct `POST /api/v1/travel/plans` (201) and validation refusals; contract-shaped message-only `"Plan a 3-day trip to Kyoto"` (no `trip` field) creating a non-null persisted plan plus a multi-turn second message-only trip in the same conversation and non-travel `"Hello"` returning `plan: null`.
- `src/test/java/com/travelassistant/planning/ConversationIT.java` (2): owner 200 vs other-user 403 `NOT_OWNER` and 404 cases on `/api/v1/conversations/{id}` and alias; conversation list; BR2.2 ask-once over HTTP both for `trip` bodies and for message-only bodies (`NO_DESTINATION` on second miss, no plan saved).
- `src/test/java/com/travelassistant/planning/OwnershipIT.java` (2): cross-user 403 `NOT_OWNER` on all plan reads, status, available, update, and delete; cross-user list/search isolation (BR2.6); 404 for unknown/malformed ids; invalid update status/rating 400.
- `src/test/java/com/travelassistant/planning/PurgeIT.java` (1): `PurgeScheduler.runOnce()` invokes the registered U3 `PurgeOperation` bean, hard-deletes expired plans/conversations and child messages, keeps younger rows, small-batch run via `TransactionTemplate`, idempotent second run.
- `src/test/java/com/travelassistant/chat/TokenIT.java` (2): 401 `TOKEN_MISSING` without token, 401 `TOKEN_INVALID` for bad and signed-out tokens, 403 `NOT_OWNER` for wrong owner on chat and conversation, 404 `NOT_FOUND` for unknown conversation.

Pre-existing tests aligned with U3 behavior: `ChatServiceTest`, `ChatControllerTest`, and `SkeletonFlowIT` (asserts non-skeleton reply, not `FIXED_REPLY`). `QdrantVectorStoreTest` includes `deleteRevisionMatchesOnlyTheNamedRevisionAndNeverDeletesOthers`.

## Coverage
- JaCoCo check is bound to `verify` in `pom.xml` (`coverage.minimum` = `0.80`, unchanged). PACKAGE rules cover `com.travelassistant.identity`, `com.travelassistant.chat`, and `com.travelassistant.planning`; BUNDLE rule also applies at `0.80`. No classes or packages are excluded.
- Last verified `./mvnw -B verify` run (2026-12-28, after review-02 fixes):
  - Unit tests: 410 (0 failures, 0 errors, 0 skipped); integration tests: 38 (0 failures, 0 errors, 0 skipped); total **448** (0 failures, 0 errors, 0 skipped).
  - `com.travelassistant.planning`: 723 / 735 lines = **98.37%**; branches 260 / 301 = **86.38%**.
  - `com.travelassistant.chat`: 214 / 216 lines = **99.07%**.
  - `com.travelassistant.identity`: 329 / 335 lines = **98.21%**.
  - Bundle: 2,840 / 2,961 lines = **95.91%**.
  - Spotless 0 changes needed (234 files); Checkstyle 0 violations; JaCoCo reported "All coverage checks have been met."
- Verify coverage numbers after any run by summing `LINE_COVERED` / (`LINE_COVERED` + `LINE_MISSED`) rows in `target/site/jacoco/jacoco.csv` for package `com.travelassistant.planning` (HTML report: `target/site/jacoco/index.html`).
- CI note: local verification command is `./mvnw -B verify`. The `ci-pipeline` stage is `SKIP` in this classic plan, so CI Pipeline is **not** executed or claimed by this plan; JaCoCo and formatting/lint gates are enforced by Maven `verify` wherever it runs.
