# Functional Specification: U3 Planning (chat, plans, saved plans, plan details)

> Unit: `u3-planning` (Bolt B3). Source of truth for workflows and state machines. Built from `unit-of-work.md` (U3 scope), `domain-design/components.md` (Planning component), `contract-design/contract-summary.md` (C1, C3, C5, C7, C8, C9, C12), and `requirements-analysis/requirements.md` (FR2, FR4, FR5, FR7). Stories covered: US2.1, US2.2, US2.3, US2.4, US3.1 to US3.4, US6.2 (full query page part), US7.1. `entities.md` holds the data model; `rules.md` holds BR2.1 to BR2.13.

## Scope

U3 builds the full travel-planning experience on top of U1's sign-in, token, and conversation skeleton:

- Chat with the assistant: destination detection, knowledge retrieval, LLM generation, online tool calls, plan assembly (FR2.1, FR2.2)
- Save plans under the caller's account (FR2.4, US2.4)
- View, list, search saved plans (US3.1 to US3.3)
- Plan details with availability and reviews (US3.4)
- Query page, plan details, saved plans list, chat history (Screens 2, 3, 5)
- Daily purge of plans and conversations older than 30 days (FR7.1, US7.1)

Not in U3: sign-in, sign-out, tokens (U1); account creation, password change (U2); document load/retrieve (U4); weather/hotel/attraction adapters (U5). U3 depends on U1 (token validation), U4 (knowledge retrieval, C7), and U5 (online info, C8).

## Endpoints (contracts C1, C3, C5, C8)

Base path `/api/v1`. Every operation except login requires a Bearer token.

```yaml
paths:
  /chat/messages:
    post:
      x-owner: U3 (full plan generation from U3 onward)
      summary: Send a chat message; a travel request returns a plan (FR2.1, FR6.2)
      requestBody:
        required: true
        content:
          application/json:
            schema:
              $ref: '#/components/schemas/ChatMessageRequest'
      responses:
        '200':
          description: Assistant reply with plan when one was made
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/ChatReply'
        '400':
          $ref: '#/components/responses/Problem'
        '401':
          $ref: '#/components/responses/Problem'
  /conversations:
    get:
      x-owner: U3
      summary: The caller's conversations, paged (FR2.3)
      parameters:
        - $ref: '#/components/parameters/Limit'
        - $ref: '#/components/parameters/Cursor'
      responses:
        '200':
          description: Page of conversations
        '401':
          $ref: '#/components/responses/Problem'
  /conversations/{conversationId}:
    get:
      x-owner: U3
      summary: One conversation with its messages; owner only (FR2.3)
      responses:
        '200':
          description: Conversation with messages
        '401':
          $ref: '#/components/responses/Problem'
        '403':
          $ref: '#/components/responses/Problem'
        '404':
          $ref: '#/components/responses/Problem'
  /travel/plans:
    get:
      x-owner: U3
      summary: The caller's saved plans, paged (FR2.4, FR4.3 without search)
      parameters:
        - $ref: '#/components/parameters/Limit'
        - $ref: '#/components/parameters/Cursor'
      responses:
        '200':
          description: Page of plans
        '401':
          $ref: '#/components/responses/Problem'
  /travel/plans/{id}:
    get:
      x-owner: U3
      summary: A plan, owner only (FR4.1)
      parameters:
        - name: id
          in: path
          required: true
      responses:
        '200':
          description: Plan
        '401':
          $ref: '#/components/responses/Problem'
        '403':
          $ref: '#/components/responses/Problem'
        '404':
          $ref: '#/components/responses/Problem'
  /travel/details:
    get:
      x-owner: U3
      summary: Plan details with availability and reviews, owner only (FR4.2)
      parameters:
        - name: planId
          in: query
          required: true
      responses:
        '200':
          description: Plan details
        '401':
          $ref: '#/components/responses/Problem'
        '403':
          $ref: '#/components/responses/Problem'
        '404':
          $ref: '#/components/responses/Problem'
  /travel/search:
    get:
      x-owner: U3
      summary: Search the caller's own plans by destination or constraint (FR4.3)
      parameters:
        - name: q
          in: query
          required: true
        - $ref: '#/components/parameters/Limit'
        - $ref: '#/components/parameters/Cursor'
      responses:
        '200':
          description: Matching plans
        '401':
          $ref: '#/components/responses/Problem'
  /travel/available:
    get:
      x-owner: U3
      summary: Available travel dates within the plan's travel window (FR4.4)
      parameters:
        - name: planId
          in: query
          required: true
      responses:
        '200':
          description: Available dates
        '401':
          $ref: '#/components/responses/Problem'
        '403':
          $ref: '#/components/responses/Problem'
        '404':
          $ref: '#/components/responses/Problem'
  /travel/status:
    get:
      x-owner: U3
      summary: Status of a plan, owner only (FR4.5)
      parameters:
        - name: planId
          in: query
          required: true
      responses:
        '200':
          description: Status
        '401':
          $ref: '#/components/responses/Problem'
        '403':
          $ref: '#/components/responses/Problem'
        '404':
          $ref: '#/components/responses/Problem'
```

## Workflow 1: Plan a trip from a request (US2.1, US2.2)

1. A signed-in user sends a chat message with destination, dates, and constraints.
2. If no destination: ask for it (BR2.2). Stop; wait for the follow-up.
3. Retrieve matching knowledge documents internally (C7, BR2.10): embed the query as QUERY; top k = 5.
4. Call the LLM (chat provider from U1's configuration; default `none` means the fixed reply until U3 wires the real call) with: the request, knowledge matches, and online data from U5 (C8).
5. Call online sources independently: weather for dates, hotels by city and minimum rating, attractions near destination (BR2.11). One failure does not block the others.
6. Assemble the plan: destination, dates, days, weather section, hotels section (minimum rating applied), attractions section, availability, reviews (each either data or unavailable with a reason; BR2.8).
7. Save the plan under the caller's account (BR2.4).
8. Return the plan and the conversationId.

## Workflow 2: Conversation context and new conversation (US2.3)

1. Each chat message is appended to the caller's Conversation (ownerUserId from the token).
2. When generating a plan, include earlier messages from the same conversation as context.
3. A new conversation starts with an empty message history; earlier conversations are not used as context (AC2.3.2).
4. Conversations older than 30 days are purged (BR2.9).

## Workflow 3: Save, list, search plans (US2.4, US3.1 to US3.3)

1. A generated plan is saved with status `draft` under the caller's account (BR2.4, BR2.7).
2. Listing returns the caller's plans paged, newest first (BR2.6).
3. Search filters the caller's plans by destination or constraint (BR2.6).
4. Another user's plans never appear (NFR15 row-level security).

## Workflow 4: Plan details with availability and reviews (US3.4)

1. A user requests plan details by planId.
2. If the user does not own the plan: 403 NOT_OWNER (BR2.5, BR2.13).
3. Return availability and reviews fields: each with a value or the explicit text "none found" (AC3.4.1).
4. Status is one of draft, planned, cancelled (BR2.7).

## Workflow 5: Daily purge (US7.1)

1. U1's scheduler calls each owning component's PurgeOperation (contract C9).
2. U3's purge deletes plans and conversations whose createdAt is 30 or more whole days before the run time (UTC) (BR2.9).
3. Hard delete; no row remains after the purge (assumption A-4).
4. Plans and conversations younger than 30 days are kept.

## Token hand-over (continued from U1)

After sign-in, U1 navigates client-side to `/chat` keeping the token in page memory (BR1.20). U3 extends `/chat` to the full query page when it lands: the same URL, now showing the plan display alongside the chat (US6.2). A reload at `/chat` shows the sign-in page (BR6.1) until the user signs in again.

## Chat model provider (change request 1, BR1.15)

- `app.llm.provider` selects one chat model: `none` (default; no model is called; the chat reply stays fixed until U3 wires the real call), `anthropic`, `openai`, or `kimi`.
- U3 calls the chosen provider for LLM generation (FR2.2). The provider's key comes from an environment variable and is never logged.
- A failed model call is classified as `LLM_TIMEOUT`, `LLM_UNAVAILABLE`, or `LLM_REJECTED` (BR1.16). Proposed HTTP statuses: 504, 503, 502 respectively.

## Screens

| Screen | Behaviour |
|---|---|
| Query page (Screen 2, `/chat`) | Message box, reply area, plan display below the reply (full plan when U3 lands; minimal fixed reply in U1's skeleton) |
| Plan details (Screen 3) | Full plan contents: destination, dates, days, weather, hotels, attractions, availability, reviews |
| Saved plans list | Paged list of the caller's plans |
| Chat history (Screen 5) | Earlier conversations with their messages |

## Mermaid diagram: plan generation flow

```mermaid
sequenceDiagram
  participant B as Browser
  participant P as Planning (U3)
  participant K as Knowledge (U4)
  participant E as ExternalInfo (U5)
  participant L as LLM provider
  B->>P: POST /api/v1/chat/messages (Bearer)
  P->>K: retrieveForPlan(query, destination)
  K-->>P: matches with scores
  P->>E: weather, hotels, attractions (independent calls)
  E-->>P: sections, each data or unavailable
  P->>L: generate plan (request + knowledge + online data)
  L-->>P: structured plan
  P->>P: save plan under caller's account
  P-->>B: 200 ChatReply with plan
```

Text fallback: the browser sends a chat message; Planning retrieves knowledge and online data independently; the LLM generates the plan; Planning saves it and returns it with the reply.

## Errors

| Case | Response |
|---|---|
| No token | 401 TOKEN_MISSING |
| Invalid, expired, or revoked token | 401 TOKEN_INVALID |
| Missing destination | 400 NO_DESTINATION |
| Plan not owned by caller | 403 NOT_OWNER |
| Unknown plan | 404 NOT_FOUND |
| Knowledge retrieval unavailable | Section marked unavailable; plan still returned |
| Online source unavailable | Section marked unavailable with reason; plan still returned |
| LLM call timed out | LLM_TIMEOUT; HTTP status set when U3 wires the call |
| LLM unavailable | LLM_UNAVAILABLE; HTTP status set when U3 wires the call |
| LLM refused | LLM_REJECTED; HTTP status set when U3 wires the call |
