# Entities: U1 Walking Skeleton

> Unit: `u1-walking-skeleton`. Source of truth for the entities U1 reads or writes. Built from `unit-of-work.md` and `requirements.md` (FR1, FR6), with the component ownership from `components.md`. Ownership follows `inception/domain-design/components.md` and `inception/contract-design/contract-summary.md`.

```yaml
entities:
  - name: User
    owner: u1-walking-skeleton (app_user table, the credential store); U2 writes accounts through U1's user store
    description: A traveller or administrator account.
    identifier: userId
    attributes:
      - name: userId
        type: identifier
        required: true
        unique: true
      - name: username
        type: text
        required: true
        unique: true
      - name: email
        type: text
        required: true
        unique: true
      - name: passwordHash
        type: text
        required: true
        note: BCrypt hash only (FR1.3)
      - name: role
        type: enum
        required: true
        allowed_values: [TRAVELLER, ADMINISTRATOR]
      - name: createdAt
        type: timestamp
        required: true
    references: []
    constraints:
      - username and email are unique across all users
  - name: TokenRevocation
    owner: u1-walking-skeleton
    description: A token ended by sign-out, kept until the token would have expired anyway (A-6).
    identifier: tokenId
    attributes:
      - name: tokenId
        type: identifier
        required: true
        unique: true
        note: the JWT id claim
      - name: revokedAt
        type: timestamp
        required: true
      - name: expiresAt
        type: timestamp
        required: true
        note: copied from the token's expiry claim
    references: []
    constraints:
      - a row is removed once the current time passes expiresAt
  - name: Conversation
    owner: u3-planning (table shape from Domain Design); created by U1 for the skeleton, handed to U3 at its Bolt
    description: One chat conversation of a user (Q5 A).
    identifier: conversationId
    attributes:
      - name: conversationId
        type: identifier
        required: true
        unique: true
      - name: ownerUserId
        type: identifier
        required: true
        note: the User who started it
      - name: createdAt
        type: timestamp
        required: true
      - name: messages
        type: list
        required: true
        note: each message has role (user or assistant), text, and sentAt
    references:
      - entity: User
        owned_by: u1-walking-skeleton
        relationship: each conversation belongs to one user
    constraints:
      - messages are only readable by ownerUserId
  - name: Caller
    owner: u1-walking-skeleton (in-process value, not stored)
    description: The identity read from a valid token (contract C5).
    attributes:
      - name: userId
        type: identifier
        required: true
      - name: role
        type: enum
        required: true
        allowed_values: [TRAVELLER, ADMINISTRATOR]
    references: []
```

## Human-readable summary

| Entity | Owner | Stored | Purpose |
|---|---|---|---|
| User | U1 (U2 writes through U1's user store) | Yes, `app_user` | Who can sign in, and with which role |
| TokenRevocation | U1 | Yes, `token_revocation` | Sign-out takes effect at once (A-6) |
| Conversation | U3 (created by U1) | Yes, `conversation` | The skeleton's chat history |
| Caller | U1 | No | Identity carried through a request (C5) |

Ownership note: the user table moved from U2 to U1 in this stage, because sign-in must read it and U1 cannot depend on U2. U1 creates the `conversation` table in the shape from Domain Design so the skeleton can store chat history (Q5 A). U3 takes ownership of that table at its Bolt and extends it; no column is renamed.
