# NFR Requirements: U2 Identity

> Unit: `u2-identity` (Bolt B2). Built by hand, outside the AI-DLC engine, on 2026-12-25. The engine did not route this unit.
> Sources: `inception/requirements-analysis/requirements.md` (NFR12, NFR13, NFR14, NFR15), U1's NFR records (`u1-walking-skeleton/nfr-requirements/`: security S1.x as NFR2.x, reliability R1.x as NFR4.x), `refined-mockups/interaction-spec.md` and `accessibility-checklist.md` (WCAG 2.2 AA, Q1). U2 adds the requirements below; it does not restate the U1 ones except where U2 relies on them.

Status values: **Met** (implemented and covered by a test in this build), **Inherited** (U1 code, unchanged, covered by U1 tests), **Partly met** (implemented, with the gap stated), **Not measured** (no target was measured in this build).

| ID | Requirement | Target | Source | Status | Evidence |
|---|---|---|---|---|---|
| NFR2.14 (S2.1) | A password is never returned, logged, or echoed by an account endpoint | zero occurrences in responses and log lines | NFR15, BR1.30, O1.2 | Met | `AccountProfile` has no password field; `AccountServiceTest.createAccountStoresTheAccountAndReturnsItsProfileWithoutThePassword`; `IdentityAccountIT.anAdministratorCreatesATravellerWhoCanSignIn` (body has no `passwordHash`); the request log records route, status and duration only |
| NFR2.15 (S2.2) | Passwords set by an account endpoint are stored only as BCrypt hashes at cost 12 | cost 12 | S1.12, BR1.1 | Met | `SecurityConfig.BCRYPT_COST` = 12; `IdentityAccountIT.theStoredPasswordIsABcryptHashNeverThePlainText` (stored value starts with `$2a$12$`) |
| NFR2.16 (S2.3) | Account creation is for Administrators only; other callers get 403 | 403 ROLE_REQUIRED for every Traveller request | A-7, AC1.1.2, C6 | Met | `AdministratorCheckTest`; `AdminUserControllerTest.aTravellerIsRefusedWith403RoleRequiredAndCreatesNothing`; `IdentityAccountIT.aTravellerIsRefusedWith403RoleRequiredAndCreatesNothing` |
| NFR2.17 (S2.4) | The password rule (12 characters, a letter, a digit) applies to every password set by U2 | 100% of set passwords checked | S1.11, A-5, BR1.14, BR1.23 | Met | `AccountServiceTest` (initial and new password refusals); `AccountControllerTest.aNewPasswordThatFailsTheRuleReturns400NamingTheField`; `IdentityAccountIT.aWeakInitialPasswordIsRefusedAndNothingIsWritten` |
| NFR2.18 (S2.5) | A caller can change only their own password; the user comes from the token | no user identifier in any account request body | BR1.26, C5 | Met | `AccountService` uses `Caller.userId()`; `PasswordChangeRequest` has no user field |
| NFR4.6 (R2.1) | A refused account write changes nothing; a failed write leaves no partial account | every refusal happens before the one write | BR1.28, BR1.13, R1.2 | Met (write path); Inherited (503 mapping) | `JdbcUserStoreTest.changePasswordRefusesAWeakPasswordBeforeAnythingIsWritten`; `AccountControllerTest.aDatabaseOutageReturns503AndChangesNothing`. The 503 mapping is U1's `GlobalExceptionHandler`; the U1 integration test `SkeletonDatabaseDownIT` covers the same handler on the sign-in path, not the account endpoints |
| NFR4.7 (R2.2) | Two concurrent creations of the same username or email yield one account | one row per username and email | BR1.21, R1.2 | Met (by constraint) | Unique constraints `app_user_username_key` and `app_user_email_key` (V1 migration, U1); the store maps the violated constraint to the field (`JdbcUserStoreTest.createNamesTheEmailFieldWhenTheEmailConstraintIsViolated`). No concurrent-load test was run |
| NFR12 | 100% of requests produce traces | 100% | NFR12, O1.1 | Inherited | U1 request filter wraps every request, including U2 endpoints |
| NFR14 | `travel-agent.request.duration` is exported per route | the metric exists for the new routes | NFR14, O1.3 | Inherited | U1 metric is keyed by route template, so `/api/v1/account` and `/api/v1/admin/users` appear without change |
| NFR15 | No secrets in source; secrets from the environment | no literal secret in U2 code | NFR15 | Met | U2 adds no secret; test passwords come from `application-test.yml` through `TestSecrets` (R-05 pattern) |
| NFR13 | HTTPS at the ingress; TLS 1.2 or later | ingress policy | NFR13 | Inherited | No change in U2 (chart unchanged) |
| P2.1 (guard, not a requirement) | Account create and password change respond within 1 second at the 95th percentile at one user | P95 under 1 s | Set by this unit, as U1 set its guards. The NFRs name no target for accounts | Not measured | BCrypt at cost 12 is the main cost (one hash per create or change, plus one check on change). No timing was taken in this build |
| UX2.1 (WCAG 2.2 AA, Q1) | The Account view meets the accessibility checklist items that apply to forms | the checklist items in `refined-mockups/accessibility-checklist.md` | Q1, interaction-spec.md | Partly met | Every field has a visible label; password fields carry `autocomplete` values (1.3.5); messages are in `aria-live` regions; the rule text is linked to the new-password field by `aria-describedby`. Not checked with a screen reader or a contrast tool |

## Gaps and open points

- **Account endpoints under database outage:** covered by a unit test that maps the database exception to 503, not by an integration test. Recorded, not hidden.
- **Timing (P2.1):** the guard is set but not measured. A measurement belongs with U2's first performance pass, with the other units' figures.
- **Accessibility (UX2.1):** the checklist was applied by reading the markup. No assistive technology was run.
