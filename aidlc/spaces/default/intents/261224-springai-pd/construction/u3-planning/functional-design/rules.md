# Business Rules: U3 Planning (chat, plans, saved plans, plan details)

> Unit: `u3-planning` (Bolt B3). The fenced `yaml` block is the source of truth for U3 rules. U1's rules (BR1.1 to BR1.19) still apply where they touch U3 endpoints: BR1.4 (token checks), BR1.5 (public routes), BR1.11 (signing key), BR1.12 (password change keeps tokens). U3 rule IDs start at BR2.1 so they do not collide with U1's.

```yaml
rules:
  - id: BR2.1
    statement: Every chat request needs a valid token; an unsigned caller gets 401 TOKEN_MISSING or TOKEN_INVALID.
    category: authorization
    applies_to: POST /api/v1/chat/messages
    trigger: a chat request arrives
    logic: IF no valid Bearer token THEN respond 401 (U1 filter, BR1.4). IF valid THEN build Caller from claims (BR1.6) and proceed.
    violation: 401 TOKEN_MISSING or TOKEN_INVALID
    source: FR1.4, AC1.3.1, AC1.3.2
  - id: BR2.2
    statement: A chat request with no destination asks the user for it before any plan is created.
    category: policy
    applies_to: chat request handling
    trigger: a travel request has no destination
    logic: IF destination is missing THEN respond asking for the missing detail; no plan is created (AC2.1.2). Ask once; if the follow-up still lacks a destination, refuse with 400 NO_DESTINATION.
    violation: 400 NO_DESTINATION
    source: AC2.1.2, contract error table
  - id: BR2.3
    statement: Each user's conversation history is kept for 30 days and used as context for that user's requests.
    category: policy
    applies_to: conversation storage and retrieval
    trigger: a chat message is sent
    logic: append user and assistant messages to the caller's Conversation (ownerUserId from token); when generating a plan, include the conversation's earlier messages as context; conversations older than 30 days are purged (FR7.1).
    violation: not applicable
    source: FR2.3, AC2.3.1, AC2.3.2
  - id: BR2.4
    statement: A generated plan is saved under the requesting user's account.
    category: policy
    applies_to: plan generation completion
    trigger: a plan is generated
    logic: write the plan to the `plan` table with ownerUserId from the Caller; status starts as draft; content holds the full plan sections.
    violation: not applicable
    source: FR2.4, AC2.4.1
  - id: BR2.5
    statement: Plan details are returned only to the owner; another user gets 403 NOT_OWNER.
    category: authorization
    applies_to: GET /api/v1/travel/plans/{id}, GET /api/v1/travel/details
    trigger: a user opens a plan or its details
    logic: IF ownerUserId does not match the Caller's userId THEN respond 403 NOT_OWNER (AC3.1.2, AC3.4.2).
    violation: 403 NOT_OWNER
    source: AC3.1.2, AC3.4.2, A-7
  - id: BR2.6
    statement: Plan lists and search return only the caller's own plans.
    category: authorization
    applies_to: GET /api/v1/travel/plans, GET /api/v1/travel/search
    trigger: a user lists or searches plans
    logic: filter by ownerUserId = Caller's userId; another user's plans never appear (US3.2, NFR15 row-level security).
    violation: not applicable
    source: US3.2, US3.3, NFR15
  - id: BR2.7
    statement: Plan status is one of draft, planned, or cancelled.
    category: constraint
    applies_to: Plan.status
    trigger: a plan is created or its status is read
    logic: status defaults to draft; allowed values are draft, planned, cancelled (AC3.3.1).
    violation: not applicable
    source: AC3.3.1
  - id: BR2.8
    statement: Each plan tab (weather, hotels, attractions, availability, reviews) shows either its data or the text "none found" / "unavailable right now with the reason" when a source fails (US5.4).
    category: policy
    applies_to: plan sections
    trigger: a plan section is assembled
    logic: IF the source succeeded THEN show its data; IF it failed THEN show unavailable with the reason (weather: source down; hotels: none at rating; attractions: source down). Availability and reviews return "none found" until a data source is confirmed.
    violation: not applicable
    source: US5.4, AC5.4.1 to AC5.4.4, open item on plan details
  - id: BR2.9
    statement: Plans and conversations older than 30 days are hard-deleted by the daily purge.
    category: calculation
    applies_to: Plan and Conversation tables
    trigger: the daily purge runs (U1's scheduler calls U3's PurgeOperation)
    logic: IF createdAt is 30 or more whole days before the run time (UTC) THEN delete the row (hard delete; assumption A-4). Plans and conversations younger than 30 days are kept.
    violation: not applicable
    source: FR7.1, AC7.1.1, AC7.1.2, A-4
  - id: BR2.10
    statement: Knowledge retrieval for plans uses DOCUMENT input type for stored chunks and QUERY input type for questions.
    category: data
    applies_to: KnowledgeRetrieval.retrieveForPlan (internal, contract C7)
    trigger: Planning asks for knowledge for a plan
    logic: embed the query as QUERY; the stored chunks were embedded as DOCUMENT by U4 (BR4.6, BR1.18). Query text: destination + ": " + request text when a destination is set, else the request text alone (BR4.17).
    violation: not reachable (input type is a required argument)
    source: BR4.6, BR1.18, CR3.2
  - id: BR2.11
    statement: Online sources (weather, hotels, attractions) are called independently; one failure does not block the others.
    category: constraint
    applies_to: ExternalInfo adapters (contract C8)
    trigger: a plan needs weather, hotels, or attractions
    logic: call each adapter independently; a failed source returns a Section with unavailable=true and a reason; the plan is still returned with the other sections filled (US5.4).
    violation: not applicable
    source: US5.4, FR5.4
  - id: BR2.12
    statement: The minimum hotel rating defaults to 4 and ranges from 1 to 5.
    category: constraint
    applies_to: Plan.minimumHotelRating
    trigger: a plan request includes a hotel rating
    logic: IF no rating is given THEN default 4; IF rating is outside 1 to 5 THEN refuse (AC5.2.1, AC5.2.2).
    violation: not applicable
    source: AC5.2.1, AC5.2.2
  - id: BR2.13
    statement: A Traveller can view their own plan details including availability and reviews; another user gets 403.
    category: authorization
    applies_to: GET /api/v1/travel/details
    trigger: a user requests plan details
    logic: IF owner matches THEN return availability and reviews (each with a value or "none found"); ELSE 403 NOT_OWNER.
    violation: 403 NOT_OWNER
    source: US3.4, AC3.4.1, AC3.4.2
```

## Rules summary

| Rule | Category | Summary | Source |
|---|---|---|---|
| BR2.1 | authorization | Token required for chat | FR1.4 |
| BR2.2 | policy | Missing destination → ask for it | AC2.1.2 |
| BR2.3 | policy | Conversation history kept 30 days, used as context | FR2.3 |
| BR2.4 | policy | Generated plan saved under caller's account | FR2.4 |
| BR2.5 | authorization | Plan details owner only | AC3.1.2, AC3.4.2 |
| BR2.6 | authorization | Plan lists/search return own plans only | US3.2, NFR15 |
| BR2.7 | constraint | Status: draft/planned/cancelled | AC3.3.1 |
| BR2.8 | policy | Plan sections: data or unavailable with reason | US5.4 |
| BR2.9 | calculation | Purge plans/conversations older than 30 days | FR7.1 |
| BR2.10 | data | Knowledge retrieval uses DOCUMENT/QUERY input types | BR4.6, BR1.18 |
| BR2.11 | constraint | Online sources independent; one failure doesn't block | US5.4 |
| BR2.12 | constraint | Hotel rating 1 to 5, default 4 | AC5.2.1, AC5.2.2 |
| BR2.13 | authorization | Plan details owner only; availability and reviews | US3.4 |
