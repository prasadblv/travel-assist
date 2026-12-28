# Entities: U3 Planning

> Unit: `u3-planning` (Bolt B3). Built from `unit-of-work.md` (U3 scope), `domain-design/components.md` (Planning component), and `requirements-analysis/requirements.md` (FR2, FR3, FR4, FR7). Source of truth for what U3 reads or writes.

```yaml
entities:
  - name: Conversation
    owner: u3-planning (table `conversation`, shape from U1's entities.md; U1 created it for the skeleton, U3 takes ownership at Bolt B5)
    description: One chat conversation of a user. Created by U1 in the skeleton, extended by U3 for the full plan flow.
    identifier: conversationId
    attributes:
      - name: conversationId
        type: identifier
        required: true
        unique: true
      - name: ownerUserId
        type: identifier
        required: true
        note: references app_user.user_id; the User who started it
      - name: createdAt
        type: timestamp
        required: true
      - name: messages
        type: list
        required: true
        note: each message has role (user or assistant), text, and sentAt
      - name: planId
        type: identifier
        required: false
        note: optional; links to a saved plan when the conversation produced one
    references:
      - entity: User
        owned_by: u1-walking-skeleton
        relationship: each conversation belongs to one user
    constraints:
      - messages are only readable by ownerUserId (NFR15 row-level security)
      - conversations older than 30 days are purged (FR7.1, AC7.1.1)
  - name: Plan
    owner: u3-planning (table `plan`)
    description: One saved travel plan generated for a user.
    identifier: planId
    attributes:
      - name: planId
        type: identifier
        required: true
        unique: true
      - name: ownerUserId
        type: identifier
        required: true
        note: references app_user.user_id; the user who requested it
      - name: destination
        type: text
        required: true
      - name: startDate
        type: date
        required: true
      - name: endDate
        type: date
        required: true
      - name: constraints
        type: text
        required: false
        note: free-form constraints from the request
      - name: minimumHotelRating
        type: integer
        required: false
        allowed_values: [1, 2, 3, 4, 5]
        default: 4
        note: minimum hotel rating for the hotel section (AC5.2.1)
      - name: status
        type: enum
        required: true
        allowed_values: [draft, planned, cancelled]
        default: draft
      - name: createdAt
        type: timestamp
        required: true
      - name: content
        type: json
        required: true
        note: the full plan: days, weather, hotels, attractions, availability, reviews sections
    references:
      - entity: User
        owned_by: u1-walking-skeleton
        relationship: each plan belongs to one user
    constraints:
      - plans are only readable by ownerUserId (NFR15 row-level security)
      - plans older than 30 days are purged (FR7.1, AC7.1.1)
  - name: PlanSection
    owner: u3-planning (in-process value, not stored separately; part of Plan.content)
    description: One section of a plan: weather, hotels, attractions, availability, reviews. Either data present or unavailable with a reason (US5.4).
    attributes:
      - name: unavailable
        type: boolean
        required: true
        note: true when the source failed
      - name: reason
        type: text
        required: false
        note: the reason the section is unavailable
      - name: data
        type: object
        required: false
        note: the section data when available
  - name: Caller
    owner: u1-walking-skeleton (in-process value, not stored; contract C5)
    description: The identity read from a valid token. U3 uses userId and role for plan ownership checks.
    attributes: [userId, role]
    references: []
```

## Human-readable summary

| Entity | Owner | Stored | Purpose |
|---|---|---|---|
| Conversation | U3 (from U1's table) | Yes, `conversation` | Chat history; extended with planId link |
| Plan | U3 | Yes, `plan` | Saved travel plan with all sections |
| PlanSection | U3 | No (part of Plan.content) | One plan section: data or unavailable |
| Caller | U1 | No | Identity carried through a request (C5) |

Ownership note: U3 takes ownership of the `conversation` table from U1 at Bolt B5. No column is renamed. The `plan` table is new in U3.
