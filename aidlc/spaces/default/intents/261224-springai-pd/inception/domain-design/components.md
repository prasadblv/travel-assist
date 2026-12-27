# Components: Spring AI Travel Assistant

> Stage: Domain Design. Decisions: Q1 to Q6 all A (modular monolith; Planning owns chat and plans; Knowledge owns documents and retrieval; External Information owns the three online sources; Identity owns accounts; retention is per owning component).
> Records: `decisions.md` (ADR-001 to ADR-004). Built from `requirements-analysis/requirements.md` (FR1 to FR7, NFR1 to NFR15) and `user-stories/stories.md`.

## Catalogue

```yaml
components:
  - name: Identity
    summary: Accounts, passwords, sign-in tokens, roles, and the sign-in pages.
    behaviour: >
      Administrators create accounts; no self-registration. Passwords are stored as BCrypt hashes and must be at least 12 characters with a letter and a digit (A-5). Sign-in issues a token valid for 60 minutes (A-6); sign-out ends the token at once through a server-side revocation list. Requests with a missing, invalid, expired, or revoked token get 401. Roles are Traveller and Administrator. Usernames and emails are unique. Other components return 403 when the caller is signed in but lacks the role or ownership (A-7).
    responsibilities:
      - Create accounts and enforce unique username and email
      - Verify passwords and let a traveller change their own password
      - Issue, validate, expire, and revoke tokens; return 401 for them
      - Answer identity and role questions for other components
      - Serve the sign-in page and the Account screen (Screens 1 and 6)
    depends_on: []
    dependents:
      - component: Planning
        interaction: Identify the caller and check plan ownership
      - component: Knowledge
        interaction: Check the caller is an Administrator for administrator operations
    external_dependencies:
      - name: PostgreSQL
        kind: database
        purpose: Stores users and the token revocation list
    entities:
      - name: User
        identifier: userId
        attributes: [username, email, passwordHash, role, createdAt]
        references: []
  - name: Planning
    summary: Chat, conversations, plan creation, saved plans, and plan details.
    behaviour: >
      Receives chat requests, asks for a destination when it is missing, and calls the Spring AI orchestration. The minimum hotel rating is sent with the plan request (AC5.2.1). Builds a plan from the request, the knowledge retrieval results, and the online sources, and saves it under the caller's account. Each plan and conversation is owned by one user; other users get 403 for plan details and never see them in lists or search (US3.1, US3.2, NFR15 enforced by row-level security in PostgreSQL). Plan details (US3.4) show the availability and reviews fields for the plan, each with a value or the text "none found". Plans and conversations created 30 or more whole days before the run time (UTC) are removed by this component's purge operation (A-4).
    responsibilities:
      - Chat and conversation handling, including the missing-destination reply and New conversation
      - Plan generation through the LLM and tools
      - Save, list, search, and open plans for the owner; plan details with availability and reviews
      - Purge its own plans and conversations older than 30 days
      - Serve the query page, plan details, saved plans, and chat history (Screens 2, 3, 5)
    depends_on:
      - component: Identity
        interaction: Caller identity and plan ownership
        style: sync
      - component: Knowledge
        interaction: Internal retrieval of matching travel documents for a plan
        style: sync
      - component: ExternalInfo
        interaction: Weather, hotel, and attraction data for a plan
        style: sync
    dependents: []
    external_dependencies:
      - name: OpenAI chat model
        kind: third-party-api
        purpose: Plan generation and tool use
    entities:
      - name: Conversation
        identifier: conversationId
        attributes: [ownerUserId, createdAt, messages]
        references:
          - entity: User
            owned_by: Identity
            relationship: each conversation belongs to one user
      - name: Plan
        identifier: planId
        attributes: [ownerUserId, destination, startDate, endDate, constraints, minimumHotelRating, status, createdAt, content]
        references:
          - entity: User
            owned_by: Identity
            relationship: each plan belongs to one user
  - name: Knowledge
    summary: Travel documents, embeddings, administrator test retrieval, and internal retrieval for plans.
    behaviour: >
      Two operations. Administrators (only) load, replace, and delete documents with optional metadata (author, source type), and run test retrieval; each document is embedded with text-embedding-3-small (1,536 dimensions) and stored in the Qdrant collection knowledge_custom. Test retrieval returns the top k matches with similarity scores, k from 1 to 20, default 5 (AC4.2.1); a value outside 1 to 20 is refused with a message (400). Travellers calling the administrator operations get 403. Planning uses internal retrieval for plans (FR2.2) for any signed-in traveller; that operation is not exposed as an endpoint and does no role check, because the knowledge base is shared and the caller is already verified by Planning. Documents are kept until an Administrator deletes them.
    responsibilities:
      - Load, replace, and delete documents (administrators)
      - Create embeddings and store vectors in knowledge_custom
      - Administrator test retrieval with top-k and scores
      - Internal retrieval for plans
      - Serve the Knowledge base screen (Screen 4), shown to administrators only
    depends_on:
      - component: Identity
        interaction: Check that the caller is an Administrator for administrator operations
        style: sync
    dependents:
      - component: Planning
        interaction: Internal retrieval of matching documents for a plan
    external_dependencies:
      - name: Qdrant
        kind: database
        purpose: Vector storage in knowledge_custom
      - name: OpenAI embeddings
        kind: third-party-api
        purpose: text-embedding-3-small embeddings
    entities:
      - name: KnowledgeDocument
        identifier: documentId
        attributes: [title, author, sourceType, loadedByUserId, loadedAt, vectorRef]
        references:
          - entity: User
            owned_by: Identity
            relationship: each document records the administrator who loaded it
  - name: ExternalInfo
    summary: Weather, hotel, and attraction sources, each behind its own adapter.
    behaviour: >
      One adapter per source: OpenWeatherMap (weather for the plan dates, FR5.1), Booking.com (hotels by city and minimum rating, FR5.2), and Google Places (attractions near the destination, FR5.3). Each adapter has its own timeout and failure result, so one failing source does not stop the others (US5.4). Results are returned as data to Planning and are not stored.
    responsibilities:
      - Fetch weather for the plan dates
      - Fetch hotels filtered by city and minimum rating
      - Fetch attractions near the destination
      - Report each source failure separately
    depends_on: []
    dependents:
      - component: Planning
        interaction: Supply online data for a plan
    external_dependencies:
      - name: OpenWeatherMap API
        kind: third-party-api
        purpose: Current and forecast weather
      - name: Booking.com API
        kind: third-party-api
        purpose: Hotel search by city and rating (OQ-2 open: rate limits and cost)
      - name: Google Places API
        kind: third-party-api
        purpose: Nearby attractions
    entities: []
```

## Shared concerns (not components)

- **Application shell**: the Spring Boot entry point, the scheduler that calls each owning component's purge operation (Q6 A), and the observability wiring for NFR12 (100% trace coverage) and NFR14 (the five named metrics). These are wiring, not business logic.
- **HTTPS and secrets (NFR13, NFR15)**: transport and secret handling are set by the infrastructure stage, not by a component.
- **API error format**: the body of 400, 401, 403, and 404 responses is for Functional Design.

## Component Diagram

```mermaid
graph LR
  Planning -->|identity and ownership| Identity
  Planning -->|internal retrieval| Knowledge
  Planning -->|online data| ExternalInfo
  Knowledge -->|admin check| Identity
```

Text fallback: Planning depends on Identity, Knowledge, and ExternalInfo; Knowledge depends on Identity; Identity and ExternalInfo depend on nothing.

## Component Summary

| Component | Purpose | Depends On | Dependents | Entities Owned |
|---|---|---|---|---|
| Identity | Accounts, passwords, tokens, roles, sign-in and Account screens | none | Planning, Knowledge | User |
| Planning | Chat, plan creation, saved plans, plan details, query and history screens | Identity, Knowledge, ExternalInfo | none | Conversation, Plan |
| Knowledge | Documents, embeddings, test and internal retrieval, Knowledge base screen | Identity | Planning | KnowledgeDocument |
| ExternalInfo | Weather, hotels, attractions | none | Planning | none |

## Entity Ownership

| Entity | Owning Component | Identifier | Attributes | References |
|---|---|---|---|---|
| User | Identity | userId | username, email, passwordHash, role, createdAt | none |
| Conversation | Planning | conversationId | ownerUserId, createdAt, messages | User (Identity) |
| Plan | Planning | planId | ownerUserId, destination, startDate, endDate, constraints, minimumHotelRating, status, createdAt, content | User (Identity) |
| KnowledgeDocument | Knowledge | documentId | title, author, sourceType, loadedByUserId, loadedAt, vectorRef | User (Identity) |

Attribute names only; types and constraints are for Functional Design (`entities.md`).

## External Dependencies

| Component | Dependency | Kind | Purpose |
|---|---|---|---|
| Identity | PostgreSQL | database | Users and token revocation list |
| Planning | OpenAI chat model | third-party-api | Plan generation and tool use |
| Knowledge | Qdrant | database | Vectors in knowledge_custom |
| Knowledge | OpenAI embeddings | third-party-api | text-embedding-3-small |
| ExternalInfo | OpenWeatherMap API | third-party-api | Weather |
| ExternalInfo | Booking.com API | third-party-api | Hotels |
| ExternalInfo | Google Places API | third-party-api | Attractions |

Plans and conversations are stored in PostgreSQL through Planning; that store is Planning's, not a separate external dependency.

## Rationale

| Component | Why it is a separate building block |
|---|---|
| Identity | Distinct concern (security) with its own change rate; every other component depends on it |
| Planning | Core business logic and the only component that owns user-facing plans |
| Knowledge | Distinct data (vectors) and lifecycle (administrator-managed documents) |
| ExternalInfo | Three third-party sources with different failure modes; isolating them meets US5.4 |

The dependency graph is acyclic. Retention (Q6 A) is not a component: each owning component purges its own data.
