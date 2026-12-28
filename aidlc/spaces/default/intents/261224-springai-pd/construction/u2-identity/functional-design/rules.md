# Business Rules: U2 Identity (accounts, passwords, Account screen)

> Unit: `u2-identity` (Bolt B2). Built from `unit-of-work.md` (U2 scope), `requirements.md` (FR1), and `components.md` (Identity component). The engine did not route this unit; no engine state was changed.
> The fenced `yaml` block is the source of truth for the U2 rules. U1's rules (`u1-walking-skeleton/functional-design/rules.md`) still apply: BR1.1 (BCrypt only), BR1.4 (token checks), BR1.5 (public routes, unchanged), BR1.12 (a password change keeps tokens), BR1.13 (database failure), BR1.14 (password rule). U2 rule IDs continue from BR1.20, so they do not collide with U1's.

```yaml
rules:
  - id: BR1.20
    statement: Only an Administrator creates accounts. A Traveller who tries gets 403 ROLE_REQUIRED.
    category: authorization
    applies_to: POST /api/v1/admin/users; AdministratorCheck (contract C6, consumed by U4)
    trigger: a signed-in caller asks to create an account
    logic: IF the caller's role is not ADMINISTRATOR THEN respond 403 ROLE_REQUIRED and create nothing. Order: token check first (401 from U1), then the body is validated (400), then the role is checked (403). A valid request from a Traveller is always 403.
    violation: 403 ROLE_REQUIRED
    source: AC1.1.2, A-7, contract C6
  - id: BR1.21
    statement: A username and an email address each belong to at most one account. A duplicate is refused and names the duplicate field.
    category: constraint
    applies_to: account creation (username and email columns of app_user)
    trigger: an account is created with a username or email already in use
    logic: IF username exists THEN 409 DUPLICATE with field "username"; ELSE IF email exists THEN 409 DUPLICATE with field "email". The database unique constraints are the backstop for two creations at the same moment; the constraint name decides the field (app_user_email_key gives "email", anything else "username"). No second account is written.
    violation: 409 DUPLICATE; field names the duplicate
    source: AC1.1.4, FR1.1, contract error table (DUPLICATE)
  - id: BR1.22
    statement: A new account needs a username, an email address, an initial password, and a role. A missing or invalid field is refused and named.
    category: validation
    applies_to: POST /api/v1/admin/users body (CreateUserRequest)
    trigger: an administrator submits the create form
    logic: IF username is blank or longer than 64 characters, OR email is blank, not an address, or longer than 254 characters, OR initialPassword is blank, OR role is not TRAVELLER or ADMINISTRATOR THEN 400 VALIDATION_FAILED with field set to the first failing field
    violation: 400 VALIDATION_FAILED; field names it
    source: FR1.1, contract CreateUserRequest, unit-of-work U2
  - id: BR1.23
    statement: Every password that is set (initial password on create, new password on change) follows the password rule of BR1.14, and the refusal names the field and the failing rule.
    category: validation
    applies_to: initialPassword (create), newPassword (change)
    trigger: a password is set through an account endpoint
    logic: IF length < 12 OR no letter OR no digit THEN 400 PASSWORD_RULE with field "initialPassword" or "newPassword" and a detail that names the failing rule (for example "Password must be at least 12 characters.")
    violation: 400 PASSWORD_RULE; the stored value does not change
    source: AC1.1.3, AC1.4.2, A-5, BR1.14
  - id: BR1.24
    statement: A password change needs the current password. A wrong current password changes nothing.
    category: authorization
    applies_to: PUT /api/v1/account/password
    trigger: a signed-in user submits the change form
    logic: IF the current password does not match the stored hash THEN 401 CREDENTIALS_INVALID with field "currentPassword", and no hash is written. The current password is checked before the new password's rule, so the rule is not reported to a caller who did not prove the current password.
    violation: 401 CREDENTIALS_INVALID; the stored hash is unchanged
    source: AC1.4.3 (precondition), FR1.3, contract /account/password (401)
  - id: BR1.25
    statement: A password change takes effect at once for sign-in. The old password stops signing in; the new one signs in. Tokens already issued are not ended (BR1.12).
    category: policy
    applies_to: password change (through U1's user store, changePassword)
    trigger: a password change is saved
    logic: IF the change is saved THEN the stored hash is the BCrypt hash of the new password; sign-in with the old password fails with 401 CREDENTIALS_INVALID; sign-in with the new password succeeds; the token that made the change stays valid until its own expiry
    violation: not applicable
    source: AC1.4.3, BR1.12, A-6
  - id: BR1.26
    statement: A signed-in user changes only their own password. The account is taken from the token, never from the request body.
    category: authorization
    applies_to: PUT /api/v1/account/password and GET /api/v1/account
    trigger: a signed-in user calls an account endpoint
    logic: the request body has no user identifier; the user is the Caller's userId. IF the Caller's user no longer exists THEN 401 TOKEN_INVALID (the token refers to no account)
    violation: 401 TOKEN_INVALID
    source: AC1.4.3 ("their own password"), A-7, contract C5
  - id: BR1.27
    statement: Any signed-in user, Traveller or Administrator, may change their own password.
    category: policy
    applies_to: PUT /api/v1/account/password
    trigger: an Administrator or a Traveller changes their password
    logic: IF the caller is signed in THEN the password change is allowed for either role. The stories speak of travellers; the contract says "the caller's own", so both roles are included (decision D5 in code-summary.md).
    violation: not applicable
    source: AC1.4.3, contract /account/password ("Change the caller's own password")
  - id: BR1.28
    statement: A refused account creation or password change writes nothing.
    category: constraint
    applies_to: account creation and password change
    trigger: any check in BR1.20 to BR1.24 fails, or the database is unreachable (BR1.13)
    logic: every check runs before the write; the write is one statement; a failed write rolls back and returns 503 DATABASE_UNAVAILABLE (U1 handler)
    violation: not applicable (the refusal is the outcome)
    source: AC1.1.3, AC1.1.4, AC1.4.2, BR1.13
  - id: BR1.29
    statement: There is no self-registration. Accounts exist only because an Administrator created them.
    category: policy
    applies_to: all account endpoints
    trigger: an unsigned caller asks for an account
    logic: no endpoint creates an account without a valid Administrator token; POST /api/v1/admin/users is the only creation route. An unsigned caller gets 401 TOKEN_MISSING.
    violation: 401 TOKEN_MISSING
    source: FR1.1 ("Users cannot self-register")
  - id: BR1.30
    statement: A password is never returned, logged, or echoed. An account response carries the profile only.
    category: constraint
    applies_to: every U2 response and log line
    trigger: an account is created, a password is changed, or a refusal is logged
    logic: the response of an account creation is AccountProfile { userId, username, email, role }; the password fields are never in a response body or a log line; the request log records the route, status, and duration only (O1.2)
    violation: not applicable
    source: BR1.1, FR1.3, NFR15, O1.2
  - id: BR1.31
    statement: The Account screen is a view of the chat page. Its address is /chat, so the public route list in BR1.5 does not change.
    category: policy
    applies_to: web app (Screen 6)
    trigger: a signed-in user opens the Account screen
    logic: the Account button on the chat page shows the Account view in the same page; the URL stays /chat; a reload at /chat shows the sign-in view (BR6.1) as before
    violation: not applicable
    source: mockups.md Screen 6 and Navigation; decision D1 in code-summary.md
  - id: BR1.32
    statement: The Create account section is shown to Administrators only. The server enforces BR1.20 whatever the page shows.
    category: policy
    applies_to: Account screen (Screen 6)
    trigger: the Account view opens
    logic: IF the profile's role is ADMINISTRATOR THEN show the Create account section; otherwise keep it hidden. The hidden state is a convenience, never the access control
    violation: not applicable
    source: AC1.1.2, AC6.3.2 (same pattern for the upload screen), mockups.md Screen 6
```

## Rules summary

| Rule | Category | Summary | Source |
|---|---|---|---|
| BR1.20 | authorization | Only an Administrator creates accounts (403 ROLE_REQUIRED) | AC1.1.2, A-7, C6 |
| BR1.21 | constraint | Username and email are unique; duplicate refused, field named | AC1.1.4 |
| BR1.22 | validation | Required fields for a new account; field named on refusal | FR1.1 |
| BR1.23 | validation | Password rule on create and change, field and rule named | AC1.1.3, AC1.4.2, BR1.14 |
| BR1.24 | authorization | Password change needs the current password (401, nothing written) | AC1.4.3 |
| BR1.25 | policy | Old password stops, new one works, tokens stay until expiry | AC1.4.3, BR1.12 |
| BR1.26 | authorization | Own account only, taken from the token | AC1.4.3, C5 |
| BR1.27 | policy | Both roles may change their own password | AC1.4.3, contract |
| BR1.28 | constraint | Refused change or create writes nothing | AC1.1.3, AC1.4.2, BR1.13 |
| BR1.29 | policy | No self-registration | FR1.1 |
| BR1.30 | constraint | Passwords never returned or logged | BR1.1, NFR15, O1.2 |
| BR1.31 | policy | Account screen is a view of /chat; no new public route | mockups Screen 6 |
| BR1.32 | policy | Create account section for Administrators only; server enforces | AC1.1.2, mockups Screen 6 |
</content>
