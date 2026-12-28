# Functional Specification: U2 Identity

> Unit: `u2-identity` (Bolt B2). Built from `unit-of-work.md` (U2 scope), `requirements.md` (FR1), `components.md` (Identity component), `user-stories/stories.md` (US1.1, US1.4, A-5, A-7), `refined-mockups/mockups.md` (Screen 6) and `interaction-spec.md`, `contract-design/contract-summary.md` (C2, C5, C6, error table), and U1's functional design (the sign-in and token behaviour U2 builds on).

## Scope

U2 adds the accounts and password behaviour on top of U1's sign-in, token, and user store:

- An Administrator creates a traveller's or an administrator's account (US1.1).
- Any signed-in user views their own account and changes their own password (US1.4).
- The Account screen (Screen 6) is a view of the chat page.
- The administrator-check interface `AdministratorCheck` (contract C6) is provided for U4.

Not in U2: sign-in, sign-out, token issue and revocation (U1, C5), password reset (out of scope, open item 7), account deletion (not in the stories), self-registration (not allowed, FR1.1).

## Endpoints

Base path `/api/v1`. All endpoints need a Bearer token (U1 filter, BR1.5), so an unsigned caller gets 401 TOKEN_MISSING.

| Method and path | Who | Purpose | Success | Refusals |
|---|---|---|---|---|
| `POST /admin/users` | Administrator | Create an account (AC1.1.1) | 201 AccountProfile | 400 VALIDATION_FAILED, 400 PASSWORD_RULE, 401 TOKEN_*, 403 ROLE_REQUIRED, 409 DUPLICATE, 503 DATABASE_UNAVAILABLE |
| `GET /account` | Any signed-in user | Read own profile (username, role) for the Account view | 200 AccountProfile | 401 TOKEN_*, 503 |
| `PUT /account/password` | Any signed-in user | Change own password (AC1.4.3) | 204 | 400 VALIDATION_FAILED, 400 PASSWORD_RULE (`newPassword`), 401 CREDENTIALS_INVALID (`currentPassword`), 401 TOKEN_*, 503 |

Body and response shapes:

```yaml
CreateUserRequest:   { username: string (1..64), email: string (address, <= 254), initialPassword: string, role: TRAVELLER | ADMINISTRATOR }
PasswordChangeRequest: { currentPassword: string, newPassword: string }
AccountProfile:      { userId: uuid, username: string, email: string, role: TRAVELLER | ADMINISTRATOR }
```

`AccountProfile` never carries a password or a hash (BR1.30).

`GET /account` is new in the contract (x-design-added) and needs confirmation (open item 5, decision D2). It lets the Account view show the username and role without decoding the token in the browser.

## Workflow 1: Administrator creates an account (US1.1, Screen 6)

1. The administrator opens the Account view; the Create account section is shown because the profile's role is ADMINISTRATOR (BR1.32).
2. They enter username, email, initial password, and role (Traveller by default), then select Create account.
3. The page sends `POST /admin/users`.
4. The server checks, in order: token (U1), body fields (BR1.22), the Administrator role (BR1.20), the password rule (BR1.23), username unused, then email unused (BR1.21).
5. The account is written with a BCrypt hash (BR1.1, cost 12) and the response is 201 with the profile.
6. The page shows "Account created for <username>." and clears the password field. The username and email fields are cleared too.

Refusals, with the message the page shows:

| Case | Code | Field | Page message |
|---|---|---|---|
| Not an administrator (only reachable by a crafted request; the section is hidden) | 403 ROLE_REQUIRED | | "You do not have access to this page." |
| Username already used (AC1.1.4) | 409 DUPLICATE | username | "That username is already in use." |
| Email already used (AC1.1.4) | 409 DUPLICATE | email | "That email address is already in use." |
| Password shorter than 12, no letter, or no digit (AC1.1.3) | 400 PASSWORD_RULE | initialPassword | the server's detail, which names the rule |
| A required field missing or not valid | 400 VALIDATION_FAILED | the field | "Check <field> and try again." |

## Workflow 2: Signed-in user changes their password (US1.4, AC1.4.2, AC1.4.3)

1. The user opens the Account view and fills Current password, New password, and Confirm new password.
2. The page checks that the two new passwords match. This check is in the page only and is not sent (decision D10). A mismatch shows "The new passwords do not match." and sends nothing.
3. The page sends `PUT /account/password` with the current and new passwords.
4. The server checks the body (BR1.22), then the current password (BR1.24), then the new password's rule (BR1.23), then writes the new hash in one statement (BR1.28).
5. The response is 204. The page shows "Password saved." and clears the three password fields.
6. The token used for the change stays valid (BR1.25). The old password no longer signs in; the new one does.

Refusals:

| Case | Code | Field | Page message |
|---|---|---|---|
| Current password wrong (AC1.4.3 precondition) | 401 CREDENTIALS_INVALID | currentPassword | "The current password is incorrect." |
| New password fails the rule (AC1.4.2) | 400 PASSWORD_RULE | newPassword | the server's detail, which names the rule |
| Confirm field differs | (page only) | confirm | "The new passwords do not match." |
| Field missing | 400 VALIDATION_FAILED | the field | "Check <field> and try again." |

A refusal that is a token problem (401 TOKEN_MISSING or TOKEN_INVALID) signs the user out to the sign-in view with "Please sign in again." (matching the chat page, BR6.1).

## Workflow 3: Account view opens (Screen 6)

1. The user selects Account in the chat page header.
2. The page calls `GET /account` and shows "Signed in as <username> (<role>)".
3. For an Administrator the Create account section appears (BR1.32). For a Traveller it stays hidden (AC1.1.2).
4. Back to chat returns to the chat view; the URL stays `/chat` (BR1.31). Sign out ends the token and returns to the sign-in view (AC1.2.4, U1).

## Errors

Every refusal is RFC 9457 Problem Details with the stable `code` and, where one applies, `field` (contract error model). The codes used by U2:

| HTTP | Code | Used by |
|---|---|---|
| 400 | VALIDATION_FAILED | every body field (BR1.22) |
| 400 | PASSWORD_RULE | create and change (BR1.23) |
| 401 | TOKEN_MISSING, TOKEN_INVALID | every endpoint (U1); TOKEN_INVALID also when the token's user no longer exists (BR1.26) |
| 401 | CREDENTIALS_INVALID | password change with a wrong current password (BR1.24, decision D3) |
| 403 | ROLE_REQUIRED | account creation by a Traveller (BR1.20) |
| 409 | DUPLICATE | username or email in use, `field` names it (BR1.21) |
| 503 | DATABASE_UNAVAILABLE | any write or read that cannot reach the database (BR1.28, U1 handler) |

No new codes are added. The detail text never echoes a password.

## Screen 6: Account view (layout)

Source: `mockups.md` Screen 6 and `interaction-spec.md`. The view is a section of the chat page with its own heading.

- Header: "Account", a "Back to chat" button, and a "Sign out" button.
- Profile line: "Signed in as <username> (<role>)".
- Change password: Current password, New password (with the rule text "At least 12 characters, with a letter and a digit."), Confirm new password, and "Save password". Every field has a visible label and an autocomplete value (`current-password`, `new-password`).
- Create account (Administrators only): Username, Email, Initial password, Role (a select, Traveller or Administrator; decision D4), and "Create account".
- Messages appear next to the form that failed, in a live region (`aria-live="polite"`), in plain words, with the rule named.

## Assumptions and decisions (summary)

The full list, with the reason for each, is in `code-generation/code-summary.md` (section "Decisions the documents do not settle"). The main ones are: the Account view lives inside `/chat` (D1); `GET /account` is added (D2); a wrong current password gives 401 CREDENTIALS_INVALID (D3); the Create account form has a role select (D4); both roles may change their password (D5).
