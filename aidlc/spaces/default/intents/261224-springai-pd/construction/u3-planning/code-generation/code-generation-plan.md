# Code Generation Plan: U3 Planning

> Unit: `u3-planning` (Bolt B3). Built from `functional-design/` (functional-spec, rules, entities), `nfr-design/`, `infrastructure-design/`, and contract-design/contract-summary.md (C1 chat, C3 plans/conversations, C5 tokens/Caller, C7/C8/C9/C12 integrations). Methodology: test-after, per `team.md`.

## Summary
- Builds: Chat, plan, and conversation endpoints with token-based authorization; daily plan/conversation purge; tracing and observability wiring.
- Touches: `src/main/java/com/travelassistant/planning/**` (controllers, services, DTOs, repository), `src/main/java/com/travelassistant/chat/` (ChatService, ChatController), `src/test/java/com/travelassistant/planning/**` (integration tests), `src/test/java/com/travelassistant/chat/` (token/ownership tests).
- Tests: plan CRUD integration tests, conversation ownership tests, token validation tests, daily purge tests; 80% JaCoCo planning-package coverage floor.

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

## Revised Steps
1. [x] **Plan entity and DTO classes** — `PlanContent`, `PlanDetails`, `PlanSummary`, `PlanNarrator`, `AvailableDatesResponse`, `TripRequest`, `TripValidator` in `src/main/java/com/travelassistant/planning/`
2. [x] **Plan controller using contract paths** — `POST /api/v1/travel/plans`, `GET /api/v1/travel/plans`, `GET /api/v1/travel/plans/{id}` (contract C3 paths, not `/api/v1/plans`)
3. [x] **Conversation controller** — `GET /api/v1/conversations/{id}` (canonical contract C3 path) and `GET /api/v1/travel/conversations/{id}` alias
4. [x] **Plan service with ownership checks** — uses C5 `Caller` identity for ownership, `findById`, `create`, `update`; `KnowledgeVectorStore.deleteRevision` removes only the named revision's vectors
5. [x] **Conversation service** — `JdbcConversationStore` with owner-scoped queries, `ChatService` integrates plan generation from both plain-language `message` and `trip` (no longer returns skeleton `"Planning will arrive in a later release."` with `plan = null`)
6. [x] **Daily purge (BR2.9 / contract C9)** — `PurgeOperation` bean registered; `PurgeScheduler` invokes it in bounded batches; `deleteRevision` in `KnowledgeVectorStore` removes only superseded revision vectors (never deletes concurrent winner's vectors)
7. [x] **Integration tests for plan CRUD and conversation access** — `PlanIT`, `ConversationIT`, `TokenIT`, `PurgeIT`, `OwnershipIT` in `src/test/java/com/travelassistant/planning/` and `src/test/java/com/travelassistant/chat/`
8. [x] **Code summary and traceability** — source-manifest.json updated; traceability.json verified; 80% JaCoCo coverage target verified locally via `./mvnw -B verify` (CI Pipeline is not run by this plan; `ci-pipeline` is SKIP)

## Key Revisions from Previous Review
- **Endpoints**: Changed from `/api/v1/plans` to `/api/v1/travel/plans` and `/api/v1/conversations/{id}` (with `/api/v1/travel/conversations/{id}` alias) per contract C3 (was incorrectly using non-contract `/api/v1/plans` paths)
- **Chat planning wired**: `ChatService` invokes plan generation for plain-language `message` requests as well as `trip` bodies, instead of returning skeleton reply; `TripValidator`, `TripMessageParser`, `SectionGatherer`, `PlanNarrator` have defined callers
- **Purge implementation**: `PurgeOperation` bean registered; `deleteRevision` in `KnowledgeVectorStore` only removes superseded revision vectors; purge deletes child rows before parents in bounded batches
- **Test targets**: Concrete test classes: `PlanIT`, `ConversationIT`, `TokenIT`, `PurgeIT`, `OwnershipIT`; `unit-test-instructions.md` references `com.travelassistant.planning` and `com.travelassistant.chat` packages
- **Coverage**: 80% JaCoCo floor for `com.travelassistant.planning` and `com.travelassistant.chat` packages; `./mvnw -B verify` verified locally with Spotless/Checkstyle clean (CI Pipeline not run; `ci-pipeline` SKIP)
- **Source manifest**: Includes `JdbcConversationStore.java`, `KnowledgeVectorStore.java`, `QdrantVectorStore.java`; traceability points at existing implemented files
