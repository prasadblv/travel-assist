# Code Generation Plan: U2 Identity

> Unit: `u2-identity` (Bolt B2). Built by hand, outside the AI-DLC engine, on 2026-12-25. The engine did not route this unit, so this plan has no engine approval record; it is the plan the build followed.
> Methodology: test-after (`team.md` Testing Posture): implement each layer, then write and run its tests. Scope: classic (no extra new-test floor), with the 80% line-coverage gate in `pom.xml` (change request 2) applied to the whole build.
> Built from `functional-design/` (rules BR1.20 to BR1.32, functional spec, entities) and the U1 record (reused code, unchanged rules).

## Summary

- Builds: account creation by an Administrator, the profile read, the password change, the administrator check for U4 (C6), and the Account view in the chat page.
- Reuses from U1 without copying: `PasswordRule` (BR1.14), `UserStore.create` and `JdbcUserStore` (BR1.1), `CurrentCaller`, `CallerAuthentication`, the token filter, `ApiException`, `Problems`, `GlobalExceptionHandler` (BR1.13), the BCrypt bean (cost 12).
- Extends U1 code: `UserStore` (three methods), `JdbcUserStore` (lookups, password change, duplicate field from the constraint name).
- Adds no table, column, index, migration, environment variable, Secret key, public route, or Helm value.

## Testing Contract (as followed)

```json
{
  "methodology": "test-after",
  "ordering": "Implement each testable layer, then write and run that layer's tests.",
  "scope": "classic",
  "source": "team.md Testing Posture, org.md scope floors (80% line coverage gate)",
  "unit_test_command": "./mvnw -q test -Dtest='com.travelassistant.identity.*Test'",
  "integration_test_command": "./mvnw -q verify -Dit.test='com.travelassistant.integration.Identity*IT' -Dtest=NONE -DfailIfNoTests=false",
  "full_build": "./mvnw -B verify"
}
```

## Steps

Each step ticks when its code and tests are done. Requirement IDs are the rules and stories the step delivers.

- [ ] Step 1: Extend the store boundary. `UserStore` gains `findById(UUID)`, `findByEmail(String)`, and `changePassword(UUID, String)`. `JdbcUserStore` implements them: the lookups use the same row mapping as `findByUsername`; `changePassword` checks the password rule (BR1.23), hashes with the shared encoder (BR1.1), and runs one `UPDATE` (BR1.28); a zero-row update is 401 TOKEN_INVALID (BR1.26). The duplicate refusal names the field from the constraint name (BR1.21). Requirements: AC1.1.4, AC1.4.1, AC1.4.3, BR1.1, BR1.21, BR1.23, BR1.26, BR1.28. Tests: `JdbcUserStoreTest` (new cases appended).
- [ ] Step 2: Account service and request types. `AccountService` (profile, create, change password), `AccountProfile`, `CreateUserRequest`, `PasswordChangeRequest`. The service does the checks in the order of BR1.22 to BR1.24, renames the password-rule field to `initialPassword` or `newPassword`, and never returns or logs a password (BR1.30). Requirements: AC1.1.1, AC1.1.3, AC1.1.4, AC1.4.2, AC1.4.3, BR1.21 to BR1.26, BR1.30. Tests: `AccountServiceTest`.
- [ ] Step 3: Administrator check (contract C6). `AdministratorCheck.requireAdministrator(Caller)` throws 403 ROLE_REQUIRED for a Traveller. Requirements: AC1.1.2, A-7, BR1.20. Tests: `AdministratorCheckTest`.
- [ ] Step 4: Create-account endpoint. `AdminUserController`: `POST /api/v1/admin/users` (201, AccountProfile). The body is validated (BR1.22), then the caller is checked (BR1.20). Requirements: FR1.1, AC1.1.1, AC1.1.2, AC1.1.3, AC1.1.4, BR1.20 to BR1.22, BR1.29. Tests: `AdminUserControllerTest`.
- [ ] Step 5: Own-account endpoints. `AccountController`: `GET /api/v1/account` (profile) and `PUT /api/v1/account/password` (204). Requirements: AC1.4.2, AC1.4.3, BR1.24 to BR1.27, BR1.28, BR1.13. Tests: `AccountControllerTest` (including the database-unavailable 503).
- [ ] Step 6: Account view in the chat page. `static/index.html` (Account button, Account section with password form and Create account section), `static/app.js` (views on the one page, no new route, text-only rendering), `static/app.css` (no inline styles). Requirements: BR1.31, BR1.32, BR6.1 (sign-in view on reload), AC1.2.4 (sign out from the Account view), the accessibility items of the refined mockups (labels, autocomplete, live messages). Tests: `AccountPageTest` (test ids, text-only rendering, autocomplete values, hidden admin section).
- [ ] Step 7: Integration tests against PostgreSQL 15 (Testcontainers): `IdentityAccountIT`. The helper `SkeletonHttp` gains a GET with a token and a PUT. Requirements: AC1.1.1 to AC1.1.4, AC1.2.1 (new account signs in), AC1.4.1 (stored as BCrypt), AC1.4.2, AC1.4.3, BR1.12, BR1.20, BR1.21, BR1.25, BR1.28. Tests: `IdentityAccountIT` (11 cases).
- [ ] Step 8: Build hygiene. `./mvnw spotless:apply` (google-java-format, the project's formatter, already in `pom.xml`) on the new and changed Java files; then `./mvnw -B verify` runs the format check, Checkstyle, all unit and integration tests, and the JaCoCo gate at 0.80. Requirements: the team Code Style (Java formatter and linter in CI). Gate: BR1.19 (change request 2).
- [ ] Step 9: Infrastructure and CI. `.github/workflows/ci.yml`: the integration step includes `Identity*IT`. No chart, Secret, ConfigMap, NetworkPolicy, or image change; `helm lint` and `helm template` are run for the dev and prod matrix to confirm nothing broke. Requirements: NFR13, BR1.17 and BR1.15 key rules (unchanged), `infrastructure-design/`.
- [ ] Step 10: Documents. `nfr-requirements/`, `nfr-design/`, `infrastructure-design/`, `code-generation/unit-test-instructions.md`, `code-summary.md`, `traceability.json`, `source-manifest.json`.

## Traceability (story to step)

| Story or rule | Steps |
|---|---|
| US1.1 create accounts (AC1.1.1 to AC1.1.4) | 1, 2, 3, 4, 7 |
| US1.4 passwords (AC1.4.1 to AC1.4.3) | 1, 2, 5, 6, 7 |
| Screen 6 (Account view) | 6, 7 |
| BR1.20 to BR1.32 | 1 to 7 (see `traceability.json`) |
| C2, C5, C6 | 3, 4, 5 |
| NFR15, NFR13, BR1.19 (gate) | 8, 9 |

## Assumptions

- The Administrator who creates an account is already signed in; no bootstrap account is created by U2 (the dev fixtures from U1 provide the first administrator).
- `initialPassword` is shown to the Administrator on the form only as typed; it is not stored anywhere except the hash.
- The Account view is the only UI for U2; the Knowledge base link and screens belong to U4 and U3.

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
