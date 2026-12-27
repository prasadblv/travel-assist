# Code Summary: U2 Identity

> Unit: `u2-identity` (Bolt B2). **Built by hand, outside the AI-DLC engine.** The engine did not route this unit, no engine state or stage approval was changed, and nothing under `.aidlc/` was edited. Recorded on 2026-12-25.

## What was built

- **Account creation by an Administrator** (US1.1, AC1.1.1 to AC1.1.4): `POST /api/v1/admin/users`. Returns 201 with the profile, never the password. Duplicates refused with 409 DUPLICATE naming the field; password rule refused with 400 PASSWORD_RULE naming `initialPassword`.
- **The caller's profile** (for the Account view): `GET /api/v1/account`.
- **Password change** (US1.4, AC1.4.2, AC1.4.3): `PUT /api/v1/account/password`. Wrong current password refused with 401 CREDENTIALS_INVALID naming `currentPassword`; new password refused with 400 PASSWORD_RULE naming `newPassword`; success is 204. Tokens already issued stay valid.
- **Administrator check for U4** (contract C6): `AdministratorCheck.requireAdministrator(Caller)`, 403 ROLE_REQUIRED for a Traveller.
- **Account view** (Screen 6): a view inside the existing `/chat` page, with a password form, and a Create account section that is shown to Administrators only.
- **Store extensions** (U1 code, extended): `UserStore` gains `findById`, `findByEmail`, and `changePassword`; `JdbcUserStore` implements them and names the duplicate field from the violated constraint.

## Files

Created (main):
- `src/main/java/com/travelassistant/identity/AccountService.java`
- `src/main/java/com/travelassistant/identity/AccountController.java`
- `src/main/java/com/travelassistant/identity/AdminUserController.java`
- `src/main/java/com/travelassistant/identity/AdministratorCheck.java`
- `src/main/java/com/travelassistant/identity/AccountProfile.java`
- `src/main/java/com/travelassistant/identity/CreateUserRequest.java`
- `src/main/java/com/travelassistant/identity/PasswordChangeRequest.java`

Changed (main):
- `src/main/java/com/travelassistant/identity/UserStore.java` (three methods added)
- `src/main/java/com/travelassistant/identity/JdbcUserStore.java` (three methods; duplicate field; shared row mapper)
- `src/main/resources/static/index.html` (Account button and Account view)
- `src/main/resources/static/app.js` (views on one page; account calls; text-only rendering)
- `src/main/resources/static/app.css` (select, hint, and message styles; no inline styles)

Created (test):
- `src/test/java/com/travelassistant/identity/AccountServiceTest.java` (12 tests)
- `src/test/java/com/travelassistant/identity/AccountControllerTest.java` (6 tests)
- `src/test/java/com/travelassistant/identity/AdminUserControllerTest.java` (8 tests)
- `src/test/java/com/travelassistant/identity/AdministratorCheckTest.java` (2 tests)
- `src/test/java/com/travelassistant/identity/AccountPageTest.java` (6 tests)
- `src/test/java/com/travelassistant/integration/IdentityAccountIT.java` (11 tests)

Changed (test):
- `src/test/java/com/travelassistant/identity/JdbcUserStoreTest.java` (7 cases added; the 6 existing ones unchanged)
- `src/test/java/com/travelassistant/integration/SkeletonHttp.java` (GET with token and PUT added; existing methods unchanged)
- `src/test/resources/application-test.yml` (two test passwords added)

Changed (CI):
- `.github/workflows/ci.yml` (integration step runs `Identity*IT` too)

Not changed: `.aidlc/` (any file), `SecurityConfig` and the public route list (BR1.5), the Flyway migrations, the Helm chart, the Dockerfile, `pom.xml`, `.gitattributes`, `.gitignore`, `AGENTS.md`, `opencode.json`, `springai-travel-assistant-spec.md`, and the approved U1 records. The U1 plan file was not touched.

## How to run

- Sign in as the dev fixture administrator, open `/chat`, select **Account**, and create an account. Sign in as the new account, open Account, and change the password.
- Tests: see `unit-test-instructions.md`.

## Results (this build)

- `./mvnw -B verify`: BUILD SUCCESS. 205 unit tests, 21 integration tests, 0 failures. Spotless and Checkstyle pass. The JaCoCo gate passes at 0.80.
- Coverage (combined data): bundle 94.9% of lines; `identity` 98.1%; the `chat` package passed the gate.
- Coverage (unit-scoped, not gated): `identity` 88.3%.
- Helm: 16 of 16 matrix cases render; `helm lint` passes. The chart is unchanged.

## Decisions the documents do not settle

These are choices made while building. Each one is a question for the human to confirm, not a settled fact. Several touch the approved stories or the contract.

| # | Decision | Why | Where it would change |
|---|---|---|---|
| D1 | The Account view is a view inside `/chat`; there is no new address, and BR1.5 (the public route list) is unchanged | Screen 6 names no address; a new public route would widen BR1.5 | `interaction-spec.md`, BR1.31 |
| D2 | `GET /api/v1/account` is added (`x-design-added`), so the Account view can show the username and role | The browser should not decode the token; the contract has no profile read | Contract summary; open item 5 must list it |
| D3 | A wrong current password gives 401 CREDENTIALS_INVALID, with `field` = `currentPassword` | The contract lists 401 for the endpoint without a code; this reuses an existing code | Contract error table, if the human wants 400 |
| D4 | The Create account form has a Role select (Traveller or Administrator, default Traveller) | The contract requires `role`; the mockup has no field for it | `mockups.md` Screen 6 |
| D5 | Both roles may change their own password | The stories say "a traveller"; the contract says "the caller's own" | Story AC1.4.3 wording, or BR1.27 |
| D6 | On `POST /admin/users` the body is validated before the role check, so a Traveller who sends an invalid body gets 400, not 403 | Simpler to keep `@Valid` on the parameter; a valid body from a Traveller always gets 403 | BR1.20 ordering note |
| D7 | Account creation returns 201 with the profile (`userId`, `username`, `email`, `role`) | The contract gives 201 with no body; the page needs the username to confirm | Contract summary |
| D8 | The duplicate field is named by a pre-check, and by the violated constraint name in the race case | A pre-check alone would not catch two simultaneous creations | None expected |
| D9 | A valid token whose account no longer exists gets 401 TOKEN_INVALID | No code fits better; the token is no longer valid for any account | Contract error table |
| D10 | The confirm-password check is done in the page only and is not sent | The mockup shows the field; no rule covers it | None |
| D11 | A new password may equal the current one; no password history | No requirement names reuse or history | Requirements, if the human wants reuse rules |
| D12 | `AdministratorCheck` is a class, not an interface, and implements contract C6 | U4 needs only the method; an interface would have one implementation | Contract wording, if U4 wants an interface |
| D13 | The username is required and at most 64 characters; no character rules beyond that | Only the length of the column is fixed | A username policy, if the team wants one |
| D14 | Log lines carry the role only (`account created: role=...`), never the username or email | O1.2 and NFR15: keep identifiers out of logs | None |
| D15 | The CI integration step runs `Identity*IT` too; `ci.yml` is U1's file, changed by one line | So the U2 integration test runs in CI | Reverse if the team wants U2 tests in a separate job |
| D16 | U1 code was extended in place: `UserStore`, `JdbcUserStore` (the duplicate detail text is now field-specific, e.g. "That username is already in use.") | The store is the one place passwords are hashed and written; a second store would copy it | The U1 record's description of `UserStore` (its methods) |
| D17 | `UserStore.changePassword` runs the password rule and returns 401 TOKEN_INVALID when no row changed | Defence in depth; a missing account must not look like success | None |

## Not verified

- No browser run of the Account view. The view is checked by reading its markup and script; the page's text-only rendering and its test ids are tested as U1's sign-in page is.
- No GitHub Actions run. The CI line was checked by reading it.
- No timing run. The 1-second P95 guard is set but not measured (NFR P2.1).
- No assistive-technology check of the form (UX2.1).
- Database outage on the account endpoints is covered by a unit test of the 503 mapping, not by an integration test. U1's `SkeletonDatabaseDownIT` covers the same handler on sign-in.
- No concurrency test for two simultaneous creations. The race path is covered by the constraint mapping test and by the constraint itself.
- The requirements and open items were not edited. The decisions above are recorded here and need a human decision, and a change request if the human accepts them, before they become requirements.
- The engine's gates, approvals, and state were not advanced; nothing here is an approval.
