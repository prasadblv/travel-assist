# Contract Summary: Spring AI Travel Assistant

> Stage: Contract Design. Built from `units-generation/unit-of-work.md`, `unit-of-work-dependency.md`, `domain-design/components.md`, and `requirements-analysis/requirements.md`.
> Answers Q1 to Q5 all A: JSON over HTTPS under `/api/v1`; RFC 9457 Problem Details errors with stable error codes; one complete JSON reply for a plan; cursor paging (`limit` default 20, maximum 100, `nextCursor`); additive changes within `/api/v1`, breaking changes in `/api/v2`.
> Endpoint paths follow the requirements: FR1.2 (login), FR3.1 (`POST /api/v1/kb/load`), FR3.3 (`POST /api/v1/kb/retrieve`), FR4.1 to FR4.5 (`/api/v1/travel/...`). Paths the requirements do not name are marked `x-design-added: true`.

## Contracts table

| # | Provider Unit | Consumer | Mechanism | Owner |
|---|---|---|---|---|
| C1 | U1 `u1-walking-skeleton` | External: public web (browser) | REST, JSON: login, logout, chat | U1 |
| C2 | U2 `u2-identity` | External: public web (browser) | REST, JSON: accounts, password | U2 |
| C3 | U3 `u3-planning` | External: public web (browser) | REST, JSON: plans, travel details, conversations | U3 |
| C4 | U4 `u4-knowledge` | External: public web (administrators) | REST, JSON: knowledge base | U4 |
| C5 | U1 `u1-walking-skeleton` | U2, U3, U4 | In-process interface: `TokenService` (issue, validate, revoke) and `Caller` | U1 |
| C6 | U2 `u2-identity` | U4 `u4-knowledge` | In-process interface: `AdministratorCheck` (role check on `Caller`) | U2 |
| C7 | U4 `u4-knowledge` | U3 `u3-planning` | In-process interface: `KnowledgeRetrieval` (internal retrieval) | U4 |
| C8 | U5 `u5-external-info` | U3 `u3-planning` | In-process interface: `OnlineInfo` (weather, hotels, attractions) | U5 |
| C9 | U1 `u1-walking-skeleton` (application shell) | U3 `u3-planning` (and any owner that registers) | In-process interface: `PurgeOperation` | U1 |
| C10 | U5 `u5-external-info` | External: OpenWeatherMap, Booking.com, Google Places | REST, JSON (provider-defined) | U5 |
| C11 | U4 `u4-knowledge` | External: Qdrant (knowledge_custom) and OpenAI embeddings | Client APIs | U4 |
| C12 | Shared PostgreSQL schema | U1 (app_user, token_revocation, and conversation for the skeleton), U3 (plan; takes over conversation from B5) | Shared schema; each table has one owner | per table, see below |

Dependency consequences: U2 depends on U1 (C5, and U2 writes accounts through U1's user store). U3 depends on U1, U4, U5. U4 depends on U2 (C6). The graph stays acyclic. The `app_user` table moved to U1 in Functional Design, so the U3-to-U2 edge added in Contract Design was removed.

## Public REST API (C1 to C4)

Base path `/api/v1`. Every operation except login requires a Bearer token (FR1.4) and can return 401. Refusals use the error codes below. Each operation names its owning unit in `x-owner`.

```yaml
openapi: 3.0.3
info:
  title: Spring AI Travel Assistant API
  version: 1.0.0
servers:
  - url: /api/v1
security:
  - bearerAuth: []
paths:
  /login:
    post:
      x-owner: U1
      security: []
      summary: Log in and receive a signed JWT, valid 60 minutes (FR1.2, A-6)
      requestBody:
        required: true
        content:
          application/json:
            schema:
              $ref: '#/components/schemas/LoginRequest'
      responses:
        '200':
          description: Token issued
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/TokenResponse'
        '400':
          $ref: '#/components/responses/Problem'
        '401':
          $ref: '#/components/responses/Problem'
  /logout:
    post:
      x-owner: U1
      x-design-added: true
      summary: End the current token at once (AC1.2.4)
      responses:
        '204':
          description: Token revoked
        '401':
          $ref: '#/components/responses/Problem'
  /chat/messages:
    post:
      x-owner: U1 (minimal chat); U3 (full plan generation from U3 onward)
      x-design-added: true
      summary: Send a chat message; a travel request returns a plan (FR2.1, FR2.2, FR6.2)
      requestBody:
        required: true
        content:
          application/json:
            schema:
              $ref: '#/components/schemas/ChatMessageRequest'
      responses:
        '200':
          description: Assistant reply, with the plan when one was made
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/ChatReply'
        '400':
          $ref: '#/components/responses/Problem'
        '401':
          $ref: '#/components/responses/Problem'
        '403':
          $ref: '#/components/responses/Problem'
        '404':
          $ref: '#/components/responses/Problem'
  /conversations:
    get:
      x-owner: U3
      x-design-added: true
      summary: The caller's conversations, paged (FR2.3)
      parameters:
        - $ref: '#/components/parameters/Limit'
        - $ref: '#/components/parameters/Cursor'
      responses:
        '200':
          description: Page of conversations
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/ConversationPage'
        '400':
          $ref: '#/components/responses/Problem'
        '401':
          $ref: '#/components/responses/Problem'
  /conversations/{conversationId}:
    get:
      x-owner: U3
      x-design-added: true
      summary: One conversation with its messages; owner only (FR2.3)
      parameters:
        - $ref: '#/components/parameters/ConversationId'
      responses:
        '200':
          description: Conversation
        '401':
          $ref: '#/components/responses/Problem'
        '403':
          $ref: '#/components/responses/Problem'
        '404':
          $ref: '#/components/responses/Problem'
  /travel/plans/{id}:
    get:
      x-owner: U3
      summary: A plan, owner only (FR4.1)
      parameters:
        - name: id
          in: path
          required: true
          schema:
            type: string
      responses:
        '200':
          description: Plan
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/PlanDetails'
        '401':
          $ref: '#/components/responses/Problem'
        '403':
          $ref: '#/components/responses/Problem'
        '404':
          $ref: '#/components/responses/Problem'
  /travel/plans:
    get:
      x-owner: U3
      x-design-added: true
      summary: The caller's saved plans, paged (FR2.4, FR4.3 without search)
      parameters:
        - $ref: '#/components/parameters/Limit'
        - $ref: '#/components/parameters/Cursor'
      responses:
        '200':
          description: Page of plans
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/PlanPage'
        '400':
          $ref: '#/components/responses/Problem'
        '401':
          $ref: '#/components/responses/Problem'
  /travel/details:
    get:
      x-owner: U3
      summary: Plan details with availability and reviews, owner only (FR4.2)
      parameters:
        - name: planId
          in: query
          required: true
          schema:
            type: string
      responses:
        '200':
          description: Plan details
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/PlanDetails'
        '401':
          $ref: '#/components/responses/Problem'
        '403':
          $ref: '#/components/responses/Problem'
        '404':
          $ref: '#/components/responses/Problem'
  /travel/search:
    get:
      x-owner: U3
      summary: Search the caller's own plans by destination or constraint, paged (FR4.3)
      parameters:
        - name: q
          in: query
          required: true
          schema:
            type: string
        - $ref: '#/components/parameters/Limit'
        - $ref: '#/components/parameters/Cursor'
      responses:
        '200':
          description: Matching plans
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/PlanPage'
        '400':
          $ref: '#/components/responses/Problem'
        '401':
          $ref: '#/components/responses/Problem'
  /travel/available:
    get:
      x-owner: U3
      summary: Available travel dates within the plan's travel window (FR4.4, AC3.3.2)
      parameters:
        - name: planId
          in: query
          required: true
          schema:
            type: string
      responses:
        '200':
          description: Available dates
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/AvailableDatesResponse'
        '401':
          $ref: '#/components/responses/Problem'
        '403':
          $ref: '#/components/responses/Problem'
        '404':
          $ref: '#/components/responses/Problem'
  /travel/status:
    get:
      x-owner: U3
      summary: Status of a plan, owner only (FR4.5, AC3.3.1)
      parameters:
        - name: planId
          in: query
          required: true
          schema:
            type: string
      responses:
        '200':
          description: Status
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/PlanStatusResponse'
        '401':
          $ref: '#/components/responses/Problem'
        '403':
          $ref: '#/components/responses/Problem'
        '404':
          $ref: '#/components/responses/Problem'
  /account/password:
    put:
      x-owner: U2
      x-design-added: true
      summary: Change the caller's own password (AC1.4.3)
      requestBody:
        required: true
        content:
          application/json:
            schema:
              $ref: '#/components/schemas/PasswordChangeRequest'
      responses:
        '204':
          description: Password changed
        '400':
          $ref: '#/components/responses/Problem'
        '401':
          $ref: '#/components/responses/Problem'
  /admin/users:
    post:
      x-owner: U2
      x-design-added: true
      summary: Administrator creates an account (FR1.1, AC1.1.1 to AC1.1.4)
      requestBody:
        required: true
        content:
          application/json:
            schema:
              $ref: '#/components/schemas/CreateUserRequest'
      responses:
        '201':
          description: Account created
        '400':
          $ref: '#/components/responses/Problem'
        '401':
          $ref: '#/components/responses/Problem'
        '403':
          $ref: '#/components/responses/Problem'
        '409':
          $ref: '#/components/responses/Problem'
  /kb/load:
    post:
      x-owner: U4
      summary: Administrator loads a document with metadata (FR3.1)
      requestBody:
        required: true
        content:
          multipart/form-data:
            schema:
              $ref: '#/components/schemas/DocumentUpload'
      responses:
        '201':
          description: Document loaded
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/DocumentSummary'
        '400':
          $ref: '#/components/responses/Problem'
        '401':
          $ref: '#/components/responses/Problem'
        '403':
          $ref: '#/components/responses/Problem'
  /kb/documents:
    get:
      x-owner: U4
      x-design-added: true
      summary: Administrator lists documents, paged (FR3.4)
      parameters:
        - $ref: '#/components/parameters/Limit'
        - $ref: '#/components/parameters/Cursor'
      responses:
        '200':
          description: Page of documents
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/DocumentPage'
        '400':
          $ref: '#/components/responses/Problem'
        '401':
          $ref: '#/components/responses/Problem'
        '403':
          $ref: '#/components/responses/Problem'
  /kb/documents/{documentId}:
    put:
      x-owner: U4
      summary: Replace a stored document (FR3.4, AC4.3.1)
      parameters:
        - $ref: '#/components/parameters/DocumentId'
      requestBody:
        required: true
        content:
          multipart/form-data:
            schema:
              $ref: '#/components/schemas/DocumentUpload'
      responses:
        '200':
          description: Replaced
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/DocumentSummary'
        '400':
          $ref: '#/components/responses/Problem'
        '401':
          $ref: '#/components/responses/Problem'
        '403':
          $ref: '#/components/responses/Problem'
        '404':
          $ref: '#/components/responses/Problem'
    delete:
      x-owner: U4
      summary: Delete a stored document (FR3.4, AC4.3.2)
      parameters:
        - $ref: '#/components/parameters/DocumentId'
      responses:
        '204':
          description: Deleted
        '401':
          $ref: '#/components/responses/Problem'
        '403':
          $ref: '#/components/responses/Problem'
        '404':
          $ref: '#/components/responses/Problem'
  /kb/retrieve:
    post:
      x-owner: U4
      summary: Administrator test retrieval, top k 1 to 20, default 5 (FR3.3, AC4.2.1)
      requestBody:
        required: true
        content:
          application/json:
            schema:
              $ref: '#/components/schemas/KnowledgeSearchRequest'
      responses:
        '200':
          description: Matches with similarity scores, highest first
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/KnowledgeSearchResponse'
        '400':
          $ref: '#/components/responses/Problem'
        '401':
          $ref: '#/components/responses/Problem'
        '403':
          $ref: '#/components/responses/Problem'
components:
  securitySchemes:
    bearerAuth:
      type: http
      scheme: bearer
  parameters:
    Limit:
      name: limit
      in: query
      schema:
        type: integer
        minimum: 1
        maximum: 100
        default: 20
    Cursor:
      name: cursor
      in: query
      schema:
        type: string
    ConversationId:
      name: conversationId
      in: path
      required: true
      schema:
        type: string
    DocumentId:
      name: documentId
      in: path
      required: true
      schema:
        type: string
  responses:
    Problem:
      description: Error in RFC 9457 Problem Details form
      content:
        application/problem+json:
          schema:
            $ref: '#/components/schemas/Problem'
  schemas:
    Problem:
      type: object
      required: [type, title, status, code]
      properties:
        type:
          type: string
        title:
          type: string
        status:
          type: integer
        code:
          type: string
          description: Stable error code, see the table below
        detail:
          type: string
        field:
          type: string
          description: Name of the field that failed, where one applies
    LoginRequest:
      type: object
      required: [username, password]
      properties:
        username:
          type: string
        password:
          type: string
          format: password
    TokenResponse:
      type: object
      required: [token, expiresInSeconds]
      properties:
        token:
          type: string
        expiresInSeconds:
          type: integer
          example: 3600
    PasswordChangeRequest:
      type: object
      required: [currentPassword, newPassword]
      properties:
        currentPassword:
          type: string
          format: password
        newPassword:
          type: string
          format: password
          minLength: 12
    CreateUserRequest:
      type: object
      required: [username, email, initialPassword, role]
      properties:
        username:
          type: string
        email:
          type: string
          format: email
        initialPassword:
          type: string
          format: password
          minLength: 12
        role:
          type: string
          enum: [TRAVELLER, ADMINISTRATOR]
    ChatMessageRequest:
      type: object
      required: [message]
      properties:
        conversationId:
          type: string
          description: Omit to start a new conversation
        message:
          type: string
        minimumHotelRating:
          type: integer
          minimum: 1
          maximum: 5
          default: 4
    ChatReply:
      type: object
      required: [conversationId, reply]
      properties:
        conversationId:
          type: string
        reply:
          type: string
        plan:
          $ref: '#/components/schemas/PlanDetails'
    ConversationPage:
      type: object
      required: [items]
      properties:
        items:
          type: array
          items:
            type: object
            required: [conversationId, firstMessage, createdAt]
            properties:
              conversationId:
                type: string
              firstMessage:
                type: string
              createdAt:
                type: string
                format: date-time
        nextCursor:
          type: string
    PlanSummary:
      type: object
      required: [planId, destination, startDate, endDate, status]
      properties:
        planId:
          type: string
        destination:
          type: string
        startDate:
          type: string
          format: date
        endDate:
          type: string
          format: date
        status:
          type: string
          enum: [draft, planned, cancelled]
    PlanPage:
      type: object
      required: [items]
      properties:
        items:
          type: array
          items:
            $ref: '#/components/schemas/PlanSummary'
        nextCursor:
          type: string
    PlanStatusResponse:
      type: object
      required: [planId, status]
      properties:
        planId:
          type: string
        status:
          type: string
          enum: [draft, planned, cancelled]
    AvailableDatesResponse:
      type: object
      required: [planId, travelWindow, availableDates]
      properties:
        planId:
          type: string
        travelWindow:
          type: object
          required: [startDate, endDate]
          properties:
            startDate:
              type: string
              format: date
            endDate:
              type: string
              format: date
        availableDates:
          type: array
          items:
            type: string
            format: date
    PlanDetails:
      type: object
      required: [planId, destination, startDate, endDate, status, days, weather, hotels, attractions, availability, reviews]
      properties:
        planId:
          type: string
        destination:
          type: string
        startDate:
          type: string
          format: date
        endDate:
          type: string
          format: date
        status:
          type: string
          enum: [draft, planned, cancelled]
        days:
          type: array
          items:
            type: object
        weather:
          $ref: '#/components/schemas/Section'
        hotels:
          $ref: '#/components/schemas/Section'
        attractions:
          $ref: '#/components/schemas/Section'
        availability:
          type: string
          description: Value, or the text "none found" (source open, see the open questions)
        reviews:
          type: string
          description: Value, or the text "none found" (source open, see the open questions)
    Section:
      type: object
      description: A tool result. Either data, or unavailable with a reason (FR5.4, US5.4)
      properties:
        data:
          type: object
        unavailable:
          type: boolean
        reason:
          type: string
        noneAtRating:
          type: string
          description: Hotels only; the message when no hotel meets the minimum rating (AC5.2.2)
    DocumentUpload:
      type: object
      required: [file, title]
      properties:
        file:
          type: string
          format: binary
        title:
          type: string
        author:
          type: string
        sourceType:
          type: string
    DocumentSummary:
      type: object
      required: [documentId, title, loadedAt]
      properties:
        documentId:
          type: string
        title:
          type: string
        author:
          type: string
        sourceType:
          type: string
        loadedAt:
          type: string
          format: date-time
    DocumentPage:
      type: object
      required: [items]
      properties:
        items:
          type: array
          items:
            $ref: '#/components/schemas/DocumentSummary'
        nextCursor:
          type: string
    KnowledgeSearchRequest:
      type: object
      required: [query]
      properties:
        query:
          type: string
        topK:
          type: integer
          minimum: 1
          maximum: 20
          default: 5
    KnowledgeSearchResponse:
      type: object
      required: [matches]
      properties:
        matches:
          type: array
          items:
            type: object
            required: [documentId, title, score]
            properties:
              documentId:
                type: string
              title:
                type: string
              excerpt:
                type: string
              score:
                type: number
                format: float
                description: Similarity score, highest first
```

### Error codes (Problem Details `code` field)

| HTTP | Code | When |
|---|---|---|
| 400 | `VALIDATION_FAILED` | A field is missing or outside its rule; `field` names it |
| 400 | `TOP_K_OUT_OF_RANGE` | topK below 1 or above 20 |
| 400 | `NO_DESTINATION` | A travel request has no destination (AC2.1.2) |
| 400 | `PASSWORD_RULE` | A password is shorter than 12 characters or lacks a letter or digit (A-5) |
| 400 | `INVALID_CURSOR` | A `cursor` value that cannot be read |
| 401 | `TOKEN_MISSING` | No Bearer token |
| 401 | `TOKEN_INVALID` | Token invalid, expired, or revoked (A-6, A-7) |
| 401 | `CREDENTIALS_INVALID` | Wrong username or password (the message does not say which) |
| 403 | `ROLE_REQUIRED` | Signed in but not an Administrator (A-7) |
| 403 | `NOT_OWNER` | Plan or conversation belongs to another user (A-7) |
| 404 | `NOT_FOUND` | Unknown id, or a page a traveller must not see (AC6.3.2) |
| 409 | `DUPLICATE` | Username or email already in use; `field` names it (AC1.1.4) |
| 409 | `CONCURRENT_UPDATE` | A document replace lost a race with another write; nothing changed, retry (U4 C4) |
| 503 | `EMBEDDING_UNAVAILABLE` | Embedding provider failed or timed out; nothing saved (U4 C4, BR4.16) |
| 503 | `VECTOR_STORE_UNAVAILABLE` | Qdrant vector store failed or timed out; nothing saved (U4 C4, BR4.16) |

`SOURCE_UNAVAILABLE` is not an error code. A failed online source is a `Section` with `unavailable: true` inside a 200 response (US5.4).

## In-process interfaces (C5 to C9)

Each is a contract between two modules of the one application.

```yaml
shared-schema:
  - interface: TokenService              # C5, owned by U1
    provider: u1-walking-skeleton
    consumers: [u2-identity, u3-planning, u4-knowledge]
    operations:
      - name: issue
        input: { userId: string, role: TRAVELLER | ADMINISTRATOR }
        returns: { token: string, expiresInSeconds: 3600 }
      - name: currentCaller
        input: request
        returns: Caller { userId: string, role: TRAVELLER | ADMINISTRATOR }
        throws: [TOKEN_MISSING, TOKEN_INVALID]
      - name: revoke
        input: token
        returns: none
        note: stores the token id in token_revocation until its expiry (A-6)
  - interface: AdministratorCheck        # C6, owned by U2
    provider: u2-identity
    consumers: [u4-knowledge]
    operations:
      - name: requireAdministrator
        input: Caller
        throws: [ROLE_REQUIRED]
  - interface: KnowledgeRetrieval        # C7, owned by U4
    provider: u4-knowledge
    consumers: [u3-planning]
    operations:
      - name: retrieveForPlan
        input: { query: string, destination: string }
        returns: list of { documentId: string, title: string, excerpt: string, score: number }
        note: no role check; not exposed as an endpoint (ADR-003)
  - interface: OnlineInfo                # C8, owned by U5
    provider: u5-external-info
    consumers: [u3-planning]
    operations:
      - name: weatherFor
        input: { destination: string, startDate: date, endDate: date }
        returns: Section
      - name: hotelsFor
        input: { city: string, minimumRating: integer 1..5 }
        returns: Section
      - name: attractionsNear
        input: { destination: string }
        returns: Section
      - note: each source failure is a Section with unavailable true, never an exception to the caller (US5.4)
  - interface: PurgeOperation            # C9, defined by U1, registered by owners
    provider: u1-walking-skeleton
    consumers: [u3-planning]
    operations:
      - name: purgeExpired
        input: { cutoffUtc: timestamp }
        returns: count of removed rows
        note: cutoff = now minus 30 whole days in UTC (A-4, AC7.1.1); U1 also purges token_revocation past expiry
```

## Shared database (C12)

```yaml
shared-schema:
  - table: app_user                      # owner U1 (sign-in reads it; U2 writes accounts through U1's user store)
    key: user_id
    columns: [username (unique), email (unique), password_hash, role, created_at]
  - table: token_revocation              # owner U1
    key: token_id
    columns: [revoked_at, expires_at]
    note: rows removed after expires_at by U1's purge
  - table: conversation                  # created and written by U1 for the skeleton; owner U3 from Bolt B5
    key: conversation_id
    columns: [owner_user_id -> app_user.user_id, created_at, messages (json)]
    row_level_security: owner only (NFR15)
  - table: plan                          # owner U3
    key: plan_id
    columns: [owner_user_id -> app_user.user_id, destination, start_date, end_date, constraints, minimum_hotel_rating, status, created_at, content (json)]
    row_level_security: owner only (NFR15)
```

## External provider contracts (C10, C11)

| Provider | Used for | Owner | Contract source | Notes |
|---|---|---|---|---|
| OpenWeatherMap | Forecast for plan dates (FR5.1) | U5 | Provider API; adapter maps to `Section` | Timeout and failure mapped to unavailable |
| Booking.com | Hotels by city and minimum rating (FR5.2) | U5 | Provider API; adapter maps to `Section` | OQ-2 open: rate limits and cost; resolve before the hotel tool is built |
| Google Places | Attractions near destination (FR5.3) | U5 | Provider API; adapter maps to `Section` | Timeout and failure mapped to unavailable |
| Qdrant | Vectors in `knowledge_custom` (FR3.2) | U4 | Qdrant client API | Collection and dimension fixed by FR3.2 (1,536) |
| OpenAI embeddings | `text-embedding-3-small` (FR3.2) | U4 | OpenAI embeddings API | Failed embedding reported (`embedding.error` metric, NFR14) |

## Contract ownership rules

- Each contract has one owning unit, named in `x-owner` or the Owner column. Only the owner changes its spec.
- Breaking changes to `/api/v1` need a new `/api/v2` path and a dated note in this file, agreed with each consumer before merge.
- Additive changes are allowed within `/api/v1`: new optional fields and new optional query parameters. Consumers ignore unknown fields.
- Error codes are stable. A new code is additive; renaming or removing one is breaking.
- Each in-process interface is changed by its owner first, and consumers are updated in the same pull request.
- Paths marked `x-design-added: true` are not named in the requirements. The human should confirm them.

## Open questions

| Contract | Question | Blocks |
|---|---|---|
| Plan details (`availability`, `reviews`) | No requirement names the data source or the value format. Until confirmed, both return "none found". | U3 (plan details) |
| Booking.com (C10) | Rate limits and cost (OQ-2) | U5 (hotel adapter) |
| Hotel rating (`minimumHotelRating`) | The 1-to-5 range and default 4 are design choices awaiting confirmation | U3 and U5 |
| Login path | FR1.2 names login but no path; `/login` is used here | U1 |
| Password reset | Not covered; out of scope unless the human adds it | U1 and U2 |
