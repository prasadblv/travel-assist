# Code Generation Plan: U4 Knowledge

> Unit: `u4-knowledge` (Bolt B4). Methodology: test-after. Scope: classic (test strategy Standard).

## Summary

- Builds: Knowledge document upload, replace, delete, list and retrieval with Qdrant vectors and PostgreSQL catalogue, plus Admin UI view.
- Touches: `src/main/java/com/travelassistant/knowledge/`, migration `V2__knowledge.sql`, `application.yml`, `index.html`/`app.js`, Helm chart and CI files.
- Tests: Unit tests in `src/test/java/com/travelassistant/knowledge/` (92 tests) plus integration test `KnowledgeFlowIT` (7 tests).

## Steps

- [ ] **Step 1 — Project structure and production configuration skeleton** (`US4.1`, `US4.2`, `US4.3`)
  - Package `src/main/java/com/travelassistant/knowledge/`; `KnowledgeConfiguration`, `KnowledgeProperties` (`app.knowledge.*`), `KnowledgeErrors`, `KnowledgeExceptionHandler`.
- [ ] **Step 2 — Test runner/configuration readiness** (project-standard Maven Surefire/Failsafe + Spring Boot Test)
  - Runner already present (`pom.xml`); verify unit-scoped command `./mvnw -B test -Dtest='com.travelassistant.knowledge.*Test'` before layer work.
- [ ] **Step 3 — Data model / database behavior implementation** (`US4.1`, `US4.3`, BR4.4, BR4.10, BR4.12, CR2.2)
  - Flyway migration `src/main/resources/db/migration/V2__knowledge.sql` creating `knowledge_document` (id, title, source_type, provider, model, dimension, revision, loaded_at) and indexes; `KnowledgeDocument`, `DocumentSummary`, `DocumentPage`, `DocumentCursor`.
- [ ] **Step 4 — Data model / database behavior tests (after implementation)**
  - `KnowledgePageTest`, `KnowledgePropertiesTest` covering keyset cursor, page bounds, property defaults and redaction.
- [ ] **Step 5 — Repository / data access implementation** (`US4.1`, `US4.3`, `US4.2`, BR4.8, BR4.11, D-U4-12)
  - `KnowledgeDocumentStore` interface + `JdbcKnowledgeDocumentStore` (JdbcClient, `FOR UPDATE` row lock); `KnowledgeVectorStore` interface + `QdrantVectorStore` (JDK `HttpClient` REST, 100-point batches, 5 s timeout, `api-key` header); `KnowledgeCollection` physical name from provider/model/dimension.
- [ ] **Step 6 — Repository / data access tests (after implementation)**
  - `QdrantVectorStoreTest` and `DocumentServiceTest` repository interactions (fake Qdrant/stub HTTP, in-memory store).
- [ ] **Step 7 — Business logic implementation** (`US4.1`, `US4.2`, `US4.3`, US2.2, BR4.4–BR4.11, BR4.16, BR4.18, CR2.1, CR3.2)
  - `DocumentReader`, `TextChunker` (1,000 chars / 150 overlap), `KnowledgeEmbedder` (`DOCUMENT`/`QUERY` input type, `EMBEDDING_UNAVAILABLE` mapping), `DocumentService` (two-phase write, replace/delete compensation, 1 MiB limit), `KnowledgeRetrievalService` (top-k, stale-revision filter, `KnowledgeMatch` with 300-char excerpt), `KnowledgeRetrieval` port (C7), `KnowledgeMetrics` (NFR14 meters), `KnowledgeStartupCheck` (collection create/dimension check).
- [ ] **Step 8 — Business logic tests (after implementation)**
  - `TextChunkerTest`, `DocumentReaderTest`, `DocumentServiceTest`, `KnowledgeRetrievalServiceTest`, `KnowledgeStartupCheckTest` (happy path and failure/edge cases: oversize file, invalid format, embedding failure leaves no visible doc, stale revision hidden, dimension mismatch refuses start).
- [ ] **Step 9 — API / endpoint implementation** (`US4.1`, `US4.2`, `US4.3`, BR4.1, BR4.19)
  - `KnowledgeAdminController` (`POST /api/v1/kb/load`, `POST /api/v1/kb/retrieve`, `PUT`/`POST` replace, `DELETE /api/v1/kb/{id}`, `GET /api/v1/kb` with cursor); Administrator role check before file read; `KnowledgeSearchRequest`/`KnowledgeSearchResponse`.
- [ ] **Step 10 — API / endpoint tests (after implementation)**
  - `KnowledgeAdminControllerTest` (401/403 unauthorized, validation errors, load/retrieve/delete/list happy paths); integration `KnowledgeFlowIT` against real PostgreSQL 15 and Qdrant 1.15.1.
- [ ] **Step 11 — Frontend behavior implementation** (`US6.3`, BR4.1)
  - Screen 4 Knowledge base view inside `/chat` in `src/main/resources/static/index.html` and `app.js`; Administrator-only visibility, text-only rendering of extracted text, `data-testid` attributes on interactive controls.
- [ ] **Step 12 — Frontend behavior tests (after implementation)**
  - Static markup/script checks in knowledge test suite (Screen 4 visibility, no inline script/style, `data-testid` presence).
- [ ] **Step 13 — Environment/build and deployment configuration** (`US4.1`, NFR14, NFR15)
  - `application.yml` (`app.knowledge` block, multipart 2 MB limits); Helm chart `values.yaml`, `configmap.yaml`, `_helpers.tpl`, `networkpolicy.yaml` (Qdrant URL, `qdrant.externalHost` required when `qdrant.enabled=false`, conditional Qdrant NetworkPolicy); `.github/workflows/ci.yml` Helm render matrix.
- [ ] **Step 14 — Documentation and traceability**
  - `code-summary.md`, `source-manifest.json`, `traceability.json` (linking plan steps and code to US4.1, US4.2, US4.3, US6.3, US2.2, BR4.x, NFR requirements).

## Verification

- Unit-scoped tests: `./mvnw -B test -Dtest='com.travelassistant.knowledge.*Test'` (see `unit-test-instructions.md`).
- Build and Test runs the human-authorized full verification command `./mvnw -B verify` and checks the 80% coverage floor on the assembled project.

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
