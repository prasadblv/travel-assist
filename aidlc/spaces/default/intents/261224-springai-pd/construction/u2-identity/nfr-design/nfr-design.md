# NFR Design: U2 Identity

> Unit: `u2-identity` (Bolt B2). Built by hand, outside the AI-DLC engine, on 2026-12-25. The engine did not route this unit.
> Patterns that meet the requirements in `nfr-requirements/nfr-requirements.md`. Each pattern names the code that carries it.

## P1. Check everything, then write once (NFR4.6, BR1.28)

Every account write runs its refusals first and then one statement:

1. The request body is validated (`@Valid`).
2. The caller is checked (`AdministratorCheck` for creation; the token for the own-account routes).
3. The password rule runs, and the current password is checked for a password change.
4. The duplicate pre-check runs (creation only).
5. One `INSERT` or one `UPDATE`. A zero-row `UPDATE` becomes 401 TOKEN_INVALID, so a missing account writes nothing.

Code: `AccountService.createAccount`, `AccountService.changePassword`, `JdbcUserStore.changePassword`.

## P2. Constraint as the last word on uniqueness (NFR4.7, BR1.21)

The pre-check gives a clear field-named refusal in the common case. The unique constraint is the backstop for two creations at the same moment. The constraint name decides the field (`app_user_email_key` gives `email`; anything else gives `username`), so the refusal names the field either way.

Code: `AccountService.createAccount` (pre-check), `JdbcUserStore.duplicateRefusal` (constraint mapping), `JdbcUserStore.EMAIL_CONSTRAINT`.

## P3. Two layers of role control (NFR2.16, BR1.20, BR1.32)

- Layer 1, the token filter (U1): every request other than the public routes needs a valid token; an unsigned request gets 401 TOKEN_MISSING.
- Layer 2, the role check: `AdministratorCheck.requireAdministrator` runs inside the one administrator endpoint. The page hides the Create account section for Travellers, but that is a convenience; the server refuses regardless.

No endpoint relies on the page to hide anything.

## P4. Secrets stay out of every output (NFR2.14, BR1.30)

- Responses are built from `AccountProfile`, which has no password field.
- Log lines: `AccountService` logs `account created: role=...` and `password changed: role=...` only. No username, email, password, or hash appears in a log line. The request log (U1) records route, status, and duration, never bodies.
- The page renders account data with `textContent` only.
- The password is held in a local variable for one call and is not stored in the `Caller`.

## P5. One password hasher for every path (NFR2.15)

The BCrypt encoder is one bean at cost 12 (`SecurityConfig.passwordEncoder`). Account creation, password change, the fixture accounts, and sign-in all use it. The unit tests use the same cost, so a test cannot pass with a weaker hash than production stores.

Trade-off: a create or change costs one BCrypt hash, and a change also costs one check. These are the slowest steps in U2 (see P2.1 in the NFR file). No cache or async path is added, because a password change must be complete before the response.

## P6. Refusals are typed (S1.4, the error model)

Every refusal is an `ApiException` with a stable code and an optional field name. `GlobalExceptionHandler` maps it to RFC 9457 Problem Details. A database outage maps to 503 DATABASE_UNAVAILABLE. The page maps the codes to plain-words messages and never shows a stack trace or a raw code.

## P7. Accessible form pattern (UX2.1)

- Every input has a `<label>`; no placeholder-only labels.
- Password inputs carry `autocomplete` values (`current-password`, `new-password`), so password managers can fill them (WCAG 3.3.8).
- The new-password rule text is linked to the field with `aria-describedby`.
- Results and errors go to `aria-live="polite"` regions next to the form that failed.
- The Confirm field is checked in the page before sending; the message names the problem ("The new passwords do not match.").

## P8. Session stays in page memory (NFR2.8, Q2 A)

A password change does not end the session. The page keeps the token in memory (as U1 does), and a token refusal on the Account view returns to sign-in, as on the chat page.

## Not designed here

- Account lockout after repeated wrong passwords: out of scope (BR1.9, Q1 A).
- Password history and reuse rules: none specified (decision D11 in `code-summary.md`).
- Row-level security for accounts: not applicable; the `app_user` table is not read by any other unit except through `UserStore`.
