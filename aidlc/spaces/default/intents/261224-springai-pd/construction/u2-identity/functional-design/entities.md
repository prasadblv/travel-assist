# Entities: U2 Identity

> Unit: `u2-identity`. Built from `unit-of-work.md` (U2 scope), `requirements.md` (FR1, US1.1, US1.4), and `components.md` (Identity component ownership). Source of truth for what U2 reads or writes. Ownership follows U1's `entities.md` (the `app_user` table moved to U1 at Functional Design, so sign-in can read it).

```yaml
entities:
  - name: User
    owner: u1-walking-skeleton (app_user table and UserStore). U2 writes accounts and password changes through U1's user store.
    identifier: userId
    reads_by_u2:
      - findById(userId)        # own profile, password change (BR1.26)
      - findByUsername(name)    # duplicate check (BR1.21), sign-in (U1)
      - findByEmail(address)    # duplicate check (BR1.21), new in U2
    writes_by_u2:
      - create(NewUser)         # account creation (BR1.20 to BR1.23, BR1.28); U1's method, unchanged in behaviour
      - changePassword(userId, rawPassword)   # new in U2; rule check and BCrypt hash inside the store (BR1.23, BR1.1)
    attributes:
      - name: userId
        type: uuid
        required: true
        unique: true
      - name: username
        type: text (1..64)
        required: true
        unique: true
      - name: email
        type: text (<= 254)
        required: true
        unique: true
      - name: passwordHash
        type: text (BCrypt, 60 characters)
        required: true
        note: never returned, logged, or echoed (BR1.30)
      - name: role
        type: enum
        required: true
        allowed_values: [TRAVELLER, ADMINISTRATOR]
      - name: createdAt
        type: timestamp
        required: true
    constraints:
      - username and email are unique (database constraints app_user_username_key and app_user_email_key)
      - a password change replaces passwordHash only; role, username, email, and createdAt do not change
    references: []

  - name: AccountProfile
    owner: u2-identity (in-process value, not stored)
    description: The part of a User an account response may carry.
    attributes:
      - name: userId
        type: uuid
      - name: username
        type: text
      - name: email
        type: text
      - name: role
        type: enum [TRAVELLER, ADMINISTRATOR]
    excludes: passwordHash, createdAt (not needed by the screen)

  - name: CreateUserRequest
    owner: u2-identity (in-process value, not stored)
    description: Body of POST /api/v1/admin/users. initialPassword is passed to the store once and never kept.
    attributes: [username, email, initialPassword, role]

  - name: PasswordChangeRequest
    owner: u2-identity (in-process value, not stored)
    description: Body of PUT /api/v1/account/password. Both passwords are used once and never kept.
    attributes: [currentPassword, newPassword]

  - name: Caller
    owner: u1-walking-skeleton (in-process value, not stored; contract C5)
    description: Identity read from the token. U2 uses userId and role; it never reads tokenId or expiry for account work.
    attributes: [userId, role, tokenId, tokenExpiresAt]

  - name: TokenRevocation
    owner: u1-walking-skeleton
    description: Not written or read by U2. A password change does not revoke tokens (BR1.25).
    attributes: []
```

## Human-readable summary

| Entity | Owner | Stored | U2 use |
|---|---|---|---|
| User | U1 (`app_user`) | Yes | Read for duplicates and profile; written for create and password change |
| AccountProfile | U2 | No | Response body of create and of the profile read |
| CreateUserRequest | U2 | No | Request body of account creation |
| PasswordChangeRequest | U2 | No | Request body of password change |
| Caller | U1 | No | Who is signed in (C5) |

No new table, column, or index. The unique constraints on `app_user` already cover AC1.1.4.
