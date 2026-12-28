# Security Requirements: U2 Identity

> Unit: `u2-identity` (Bolt B2). Built from `functional-spec` (BR1.20–BR1.32) and `rules` (BR1.1–BR1.14). Built by hand, outside the AI-DLC engine, on 2026-12-25. Sources: `inception/requirements-analysis/requirements.md` (NFR15), U1's NFR records (security S1.x as NFR2.x), U2's own rules (BR1.20 to BR1.32).

Status values: **Met** (implemented and covered by a test in this build), **Inherited** (U1 code, unchanged, covered by U1 tests).

| ID | Requirement | Target | Source | Status | Evidence |
|---|---|---|---|---|---|
| NFR2.14 (S2.1) | A password is never returned, logged, or echoed by an account endpoint | zero occurrences in responses and log lines | NFR15, BR1.30, O1.2 | Met | `AccountProfile` has no password field; `AccountServiceTest.createAccountStoresTheAccountAndReturnsItsProfileWithoutThePassword`; `IdentityAccountIT.anAdministratorCreatesATravellerWhoCanSignIn` (body has no `passwordHash`); the request log records route, status and duration only |
| NFR2.15 (S2.2) | Passwords set by an account endpoint are stored only as BCrypt hashes at cost 12 | cost 12 | S1.12, BR1.1 | Met | `SecurityConfig.BCRYPT_COST` = 12; `IdentityAccountIT.theStoredPasswordIsABcryptHashNeverThePlainText` (stored value starts with `$2a$12$`) |
| NFR2.16 (S2.3) | Account creation is for Administrators only; other callers get 403 | 403 ROLE_REQUIRED for every Traveller request | A-7, AC1.1.2, C6 | Met | `AdministratorCheckTest`; `AdminUserControllerTest.aTravellerIsRefusedWith403RoleRequiredAndCreatesNothing`; `IdentityAccountIT.aTravellerIsRefusedWith403RoleRequiredAndCreatesNothing` |
| NFR2.17 (S2.4) | The password rule (12 characters, a letter, a digit) applies to every password set by U2 | 100% of set passwords checked | S1.11, A-5, BR1.14, BR1.23 | Met | `AccountServiceTest` (initial and new password refusals); `AccountControllerTest.aNewPasswordThatFailsTheRuleReturns400NamingTheField`; `IdentityAccountIT.aWeakInitialPasswordIsRefusedAndNothingIsWritten` |
| NFR2.18 (S2.5) | A caller can change only their own password; the user comes from the token | no user identifier in any account request body | BR1.26, C5 | Met | `AccountService` uses `Caller.userId()`; `PasswordChangeRequest` has no user field |
| NFR15 | No secrets in source; secrets from the environment | no literal secret in U2 code | NFR15 | Met | U2 adds no secret; test passwords come from `application-test.yml` through `TestSecrets` (R-05 pattern) |
