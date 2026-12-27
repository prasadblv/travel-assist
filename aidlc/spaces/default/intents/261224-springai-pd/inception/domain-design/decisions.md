# Architecture Decision Records: Domain Design

> Stage: Domain Design. Components are in `components.md`.

## ADR-001: Modular monolith for the first release

**Context.** The product is one Spring Boot application with a single team. The stories need one login, one chat, and one knowledge base, and share one database. Separate services would add network calls, deployment units, and tracing for no current benefit. The spec asks for Kubernetes, so a later split is still possible.

**Decision.** One deployable Spring Boot application. Each component is a Java module with its own package, entities, and service interface. Modules talk to each other through those interfaces, not through shared tables. Units Generation decides how the modules are packaged.

**Consequences.**
- Positive: one build, one deploy, simple local testing; module boundaries keep a later split possible.
- Negative: discipline is needed to keep modules apart; a shared database makes accidental coupling easy.

**Alternatives Rejected.**
- Separate services per component (Q1 B): more moving parts than a single team and the current scale justify.
- One package with no module boundaries: quick to start, but it makes the later split and the ownership rules in `components.md` impossible to enforce.

## ADR-002: Planning owns chat, conversations, plans, and plan details

**Context.** Chat, plan generation, saved plans, and plan details (US3.4) all use the same user conversation and the same LLM orchestration with Spring AI tools. Splitting them would need the same data passed back and forth.

**Decision.** A single Planning component owns Conversation and Plan and calls Identity, Knowledge, and ExternalInfo.

**Consequences.**
- Positive: one place for the orchestration and ownership rules (US3.1, US3.2, US3.4).
- Negative: Planning is the largest component; it must stay focused on the flow and leave the adapters to the others.
- Open point: the requirements do not name the source of the availability and reviews values in plan details (US3.4). Until one is confirmed, Planning returns "none found" for both fields. Functional Design must name the source.

**Alternatives Rejected.**
- Chat and planning as separate components (Q2 B): would split the conversation state across two owners.
- Plan details in ExternalInfo: it has no plan ownership and would need Identity and Planning data it does not own.

## ADR-003: Knowledge owns documents, embeddings, and retrieval; ExternalInfo has one adapter per source

**Context.** Loading documents (Administrators, US4.1 to US4.3) and retrieving them for plans (FR2.2) share the vector store and the embedding model. Administrators need test retrieval (US4.2) that travellers cannot use (AC4.2.2), but plans need retrieval for travellers. The three online sources (US5.1 to US5.3) fail independently (US5.4).

**Decision.** Knowledge is one component with two operations: administrator operations (load, replace, delete, test retrieval, all with a role check) and internal retrieval for Planning (no endpoint, no role check). ExternalInfo is one component with one adapter per source, each with its own timeout and failure result.

**Consequences.**
- Positive: one owner for vector data; the traveller refusal (403) applies to the endpoints only, so plan retrieval works; a failing source is reported on its own.
- Negative: two operations with different access rules must be kept apart in code and tests.

**Alternatives Rejected.**
- Loading and retrieval split (Q3 B): the same vector store and model would have two owners.
- One component per online source (Q4 B): three components for three thin adapters adds boundaries without benefit.
- One retrieval endpoint with a role check for all callers: would block travellers from plans, which FR2.2 requires.

## ADR-004: Identity owns accounts; retention is per owning component

**Context.** Accounts, passwords, tokens, and roles are needed by every component (FR1.x). Retention (FR7.1, A-4) removes plans and conversations after 30 days.

**Decision.** Identity is one component for users, passwords, tokens, and roles, with a server-side revocation list so sign-out works (A-6). Each owning component (Planning for plans and conversations) removes its own expired data through a daily scheduler in the application shell, which calls each owning component's purge operation.

**Consequences.**
- Positive: each component keeps control of its own data; one schedule.
- Negative: the shell must call every purge operation; a new owning component must register its purge.

**Alternatives Rejected.**
- Identity inside Planning (Q5 B): would make every other component depend on Planning for security.
- A separate Retention component (Q6 B): it would have to know the data of every component and would own no data itself.
