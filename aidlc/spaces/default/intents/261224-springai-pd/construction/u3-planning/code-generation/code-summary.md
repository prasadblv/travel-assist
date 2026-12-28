# Code Summary: U3 Planning

> Unit: `u3-planning` (Bolt B3). Built and verified inside the AI-DLC workspace against real PostgreSQL 15 Testcontainers. Methodology: test-after (`team.md`). Latest verification: `./mvnw -q -B spotless:apply` then `./mvnw -B verify` -> **BUILD SUCCESS** (2026-12-28, after `review-02.md` fixes).

## What was built

### Plain-language and structured chat plan generation (`ChatService`, `TripMessageParser`, `PlanService`, `PlanNarrator`)
- `POST /api/v1/chat/messages` handles contract-shaped `ChatMessageRequest` bodies `{ "conversationId", "message", "minimumHotelRating" }` (what `contract-summary.md` defines and `src/main/resources/static/app.js` sends). It also supports an additive optional `trip` shortcut; no `trip` field is required to get a plan.
- **Intent classification and deterministic extraction (`TripMessageParser`)**: a plain-language message is a travel request when it contains travel keywords (`plan`, `planning`, `trip`, `itinerary`, `holiday`, `vacation`, `travel`, `getaway`) or a destination phrase (`to <Place>`, `in <Place>`). Destination is extracted from `to`/`in` (1-3 capitalized words, month names excluded). Explicit `YYYY-MM-DD` dates are used when present; otherwise duration (`"3-day"`, `"5 days"`, default 3 days) sets `startDate` = clock date + 1 day (tomorrow) and `endDate` = `startDate + duration - 1`. `constraints` carries the bounded message text (<=500 chars).
- **BR2.2 ask-once for destination-less travel messages**: runs for BOTH plain-language travel messages without a destination (e.g. `"I want to plan a holiday"`) and structured `trip` bodies without a destination. First turn returns 200 with `"Which city would you like to plan for?"` and `plan = null`, saving no plan. If the next turn in the same conversation (answering that prompt) still has no destination, it refuses `400 NO_DESTINATION`.
- **Non-travel chat**: messages with no travel intent (`"Hello"`, `"Tell me about Kanazawa"`) go to `plainChat` -> `PlanNarrator.reply` with conversation history (returns a prompt asking for destination/dates under `provider=none`, or an LLM reply when a model is configured), with `plan = null`.
- **Generation, BR2.3 history, and persistence**: for a trip request, `TripValidator.trip` and `TripValidator.rating` (default 4, range 1-5) run before external calls. `ChatService` loads `conversations.recentMessages(owner, conversationId, properties.contextMessages())` for **plan generation too** (BR2.3, Workflow 2), and `PlanService.createPlan` passes that bounded history into `PlanNarrator.narrate(trip, rating, info, history)` (prior USER/ASSISTANT messages sent in `LlmRequest` before the facts JSON when a model is configured) and folds prior user messages into the knowledge query context passed to `SectionGatherer`. `PlanService` saves a `StoredPlan` under the caller's `userId` with status `draft` (BR2.4, BR2.7). User and assistant messages are stored in the conversation with `plan_id` linked on the assistant message; `ChatReply` returns the narrative and non-null `plan`. Model failure (`LLM_TIMEOUT` 504, `LLM_UNAVAILABLE` 503, `LLM_REJECTED` 502) rolls back the whole transaction so nothing is saved.

### Knowledge-derived attractions (AC2.2.1)
- `PlanService.withKnowledgeAttractions` merges names extracted from knowledge excerpts (capitalized place/museum names such as `Louvre`, `Musée d'Orsay`, `Centre Pompidou`, with fallback to the knowledge document title when an excerpt has no capitalized names) into the `attractions` section's `attractions` list (alongside online attractions, deduplicated by name), recording `knowledgeSources` and `onlineUnavailableReason` when the online source was unavailable. Because the merged `Section` is passed into both `PlanNarrator` and `PlanContent`, the saved plan's `attractions` section and the plain narrative both name the knowledge museums. Verified by unit test with `Louvre, Musée d'Orsay, and Centre Pompidou`.

### Plan and conversation endpoints (contract C3, `PlanController`, `ConversationController`)
All authenticated by U1's token filter and owner-scoped:
- `POST /api/v1/travel/plans` (201) — direct plan creation from `PlanCreateRequest`.
- `GET /api/v1/travel/plans` — caller's plans newest first with `limit` (default 20, 1..100) and opaque cursor (`PageCursor`, `INVALID_CURSOR` on bad cursor).
- `GET /api/v1/travel/plans/{id}` — `PlanDetails`, owner only.
- `PUT /api/v1/travel/plans/{id}` — update status (`draft`, `planned`, `cancelled`) and/or trip fields/rating with validation.
- `DELETE /api/v1/travel/plans/{id}` — 204 No Content, owner only.
- `GET /api/v1/travel/details?planId=` — `PlanDetails` including `availability` and `reviews` (`"none found"` per BR2.8/BR2.13).
- `GET /api/v1/travel/search?q=&limit=&cursor=` — owner-only search over destination and constraints.
- `GET /api/v1/travel/available?planId=` — `AvailableDatesResponse` listing every date in the travel window.
- `GET /api/v1/travel/status?planId=` — `PlanStatusResponse`.
- `GET /api/v1/conversations` — caller's conversations newest first, cursor paged.
- `GET /api/v1/conversations/{id}` (canonical contract C3 path) and alias `GET /api/v1/travel/conversations/{id}` (plus `GET /api/v1/travel/conversations` list) — `ConversationDetail` with ordered messages and `planId` links.

Single-resource ownership order: parse UUID (malformed -> 404 `NOT_FOUND`); `ownerOf(id, notBefore)` under narrow `owner-check` RLS scope (absent or older than 30-day retention -> 404; different owner -> 403 `NOT_OWNER`); then owner-scoped fetch (`app.user_id` RLS setting plus explicit `owner_user_id` SQL predicate). Store calls set PostgreSQL `set_config(..., true)` inside `@Transactional` boundaries.

### Daily purge (BR2.9, contract C9)
- `PlanningPurgeOperation` (`@Component` implementing `PurgeOperation`) is discovered by U1's `PurgeScheduler` via `ObjectProvider<PurgeOperation>` (verified in `PurgeIT` via `PurgeScheduler.runOnce()`).
- In one transaction with `app.scope = 'purge'`, deletes in bounded batches (default 500): child `conversation_message` rows of expired conversations first, then expired `conversation` rows, then nulls `plan_id` on surviving messages and deletes expired `plan` rows, looping until no full batch remains. Idempotent. Increments `travel-agent.plan.purged`; `PlanService` increments `travel-agent.plan.created`.

### `KnowledgeVectorStore.deleteRevision` correctness
- `deleteRevision(collection, documentId, revisionId)` filters by exact `documentId` AND `revisionId` in one Qdrant `must` array (fixed earlier `putArray("must")` overwrite bug that dropped `documentId`). Never deletes a concurrent winner's revision vectors. Covered by `QdrantVectorStoreTest.deleteRevisionMatchesOnlyTheNamedRevisionAndNeverDeletesOthers`.

### Redundant DTO and plan/traceability hygiene (review-02 R-11 to R-13)
- Deleted unused duplicate `src/main/java/com/travelassistant/planning/ChatReply.java` (canonical record is `com.travelassistant.chat.ChatReply` used by `ChatController`/`ChatService`) and removed its test-only instantiation and manifest entry.
- `code-generation-plan.md` citations fixed (`C2` -> `C1`/`C3`/`C5`/`C7`/`C8`/`C9`, C3 labels on `/api/v1/travel/plans` and canonical `/api/v1/conversations/{id}` instead of "C1-aligned", `C5/C6` -> `C5` ownership, broken backtick `` `TokenIT, `` fixed, CI claim corrected to local `./mvnw -B verify` with CI Pipeline explicitly not run). Testing Contract JSON block untouched.
- `traceability.json` updates: `BR2.3` -> `PlanService.java` (passes history into `PlanNarrator` and gatherer context); `AC2.2.1` -> `PlanService.java` (`withKnowledgeAttractions` mapping implemented and tested); `NFR13.1` -> `src/main/resources/application.yml` (server/transport settings file; TLS 1.2+ termination itself is ingress-level outside U3 application code); chat intent rows (`AC2.1.1`, `AC2.1.2`, `US2.1`, `FR2.1`, `FR2.2`) point to real `ChatService`/`TripMessageParser` files now implementing plain-language planning. All `upstream_ids` match `coverage` 1:1 and sensor `pass: true`.

## Verification results (measured)

Command run: `./mvnw -q -B spotless:apply` then `./mvnw -B verify`, on 2026-12-28 (after review-02 fixes). Nothing in `src/` or `pom.xml` changed after this run.

- Result: **BUILD SUCCESS** (1m 44s total).
- Unit tests (Surefire): **410** run, **0 failures, 0 errors, 0 skipped** (includes 45 planning-package unit tests and 25 chat-package unit tests).
- Integration tests (Failsafe): **38** run, **0 failures, 0 errors, 0 skipped** (28 pre-existing ITs including `SkeletonFlowIT` 8, `KnowledgeFlowIT` 7 with real Qdrant + PostgreSQL, `IdentityAccountIT` 11, plus 10 U3 ITs: `PlanIT` 3, `ConversationIT` 2, `OwnershipIT` 2, `PurgeIT` 1, `TokenIT` 2).
- Total: **448 tests, 0 failures, 0 errors, 0 skipped**.
- JaCoCo combined line coverage (from `target/site/jacoco/jacoco.csv`):
  - `com.travelassistant.planning`: **723 / 735 lines = 98.37%** (branch: 260/301 = 86.38%).
  - `com.travelassistant.chat`: **214 / 216 lines = 99.07%**.
  - `com.travelassistant.identity`: **329 / 335 lines = 98.21%**.
  - Whole bundle: **2,840 / 2,961 lines = 95.91%**.
- JaCoCo gate: `"All coverage checks have been met."` `pom.xml` `coverage.minimum` is `0.80`; PACKAGE rules cover `identity`, `chat`, and `planning`, BUNDLE rule covers the bundle. No excludes added, no thresholds lowered.
- Spotless: `0 needs changes` (234 files). Checkstyle: `0 Checkstyle violations`.
- Traceability sensor: `aidlc engine sensor-traceability --stage code-generation --output-path aidlc/spaces/default/intents/261224-springai-pd/construction/u3-planning/code-generation/traceability.json` -> `{"pass":true,"gaps":[],"orphans":[],"missing_from_table":[],"missing_from_upstream_ids":[],"invalid_entries":[],"invalid_targets":[],"findings_count":0}`.

## How to run
1. Start Docker.
2. Run `./mvnw -B verify` (optionally `./mvnw -q -B spotless:apply` first).
3. Inspect `target/site/jacoco/index.html` and `target/site/jacoco/jacoco.csv`.

## Genuinely unverified / out-of-scope items (not claimed here)
- **No live paid LLM call**: model-backed `PlanNarrator` paths (including plan narration with prior conversation history in `LlmRequest`) are covered with mocked `LlmClient` unit tests; end-to-end ITs run with default `app.llm.provider=none` using deterministic extraction and plain narrative.
- **Plain-language extraction scope**: deterministic rule-based extraction (destination after `to`/`in`, ISO dates, `N-day`/`N days` duration, keyword intent) rather than full free-text NLP — complex phrasing outside these patterns goes through BR2.2 ask-once or chat reply. Structured `trip` bodies remain supported for callers that want exact dates.
- **No live external online source or knowledge embedding call in U3 ITs**: weather/hotels/attractions sources are disabled by default and return unavailable sections inside a 200 plan (exercised end-to-end in ITs). U3 ITs simulate knowledge failure offline via `http://127.0.0.1:1` to verify `knowledgeUnavailable` degradation; knowledge-sourced attraction mapping is unit-tested with realistic `KnowledgeMatch` excerpts. U4's real Qdrant + embedding-stub retrieval is exercised by U4's pre-existing `KnowledgeFlowIT` (passing).
- **RLS note**: Testcontainers connects as its superuser DB role (bypasses PostgreSQL RLS); stores also filter explicitly by `owner_user_id` in every SQL query and set `app.user_id`/`app.scope`. Non-superuser role behavior of RLS policies is not separately asserted by a non-superuser session test.
- **Performance NFRs (latency/throughput/load)**: not measured locally (no load test; `performance-validation` is `SKIP`). Request tracing/metrics run in-process (`traceId` present on all route-template request logs).
- **Browser UI panels (Screens 3 and 5 rich plan/history views)**: existing `/chat` page (`app.js`) posts `{ conversationId, message }` — which now triggers real plan generation — and renders `reply.reply` (the full plan narrative) plus `conversationId`, but dedicated saved-plan list, plan-tab, and chat-history panels are not added here.
- **CI Pipeline**: `ci-pipeline` is `SKIP` in this plan. `./mvnw -B verify` (with all JaCoCo, Spotless, and Checkstyle gates) was verified locally, not run by a remote CI Pipeline in this workflow.
