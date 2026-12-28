# Units of Work: Spring AI Travel Assistant

> Stage: Units Generation. Built from `domain-design/components.md` and `decisions.md` (ADR-001 modular monolith), and from the requirements in `requirements-analysis/requirements.md` (FR1 to FR7, NFR1 to NFR15). Answers Q1 to Q5 all A. Plan approved by the human.

## Unit table

| Unit ID | Directory | Kind | Complexity | Deployment | Components covered |
|---|---|---|---|---|---|
| U1 | `u1-walking-skeleton` | service | M | Shared (one deployable application) | Identity (sign-in, token), Planning (minimal chat) |
| U2 | `u2-identity` | service | M | Shared | Identity (accounts, passwords, roles, Account screen) |
| U3 | `u3-planning` | service | L | Shared | Planning (full) |
| U4 | `u4-knowledge` | service | L | Shared | Knowledge |
| U5 | `u5-external-info` | service | M | Shared | ExternalInfo |

Deployment is "shared" for all units: they are modules of one Spring Boot application (Q4 A, ADR-001), built and deployed together. Each unit is still developed, tested, and reviewed on its own.

## Unit responsibilities

### U1 `u1-walking-skeleton` (first unit, walking skeleton)
- Sign-in page and token issue, validation, and 60-minute expiry (US1.2, US1.3, US6.1); sign-out and the revocation list, kept until each token's expiry (A-6)
- Password storage as BCrypt hashes (US1.4, AC1.4.1)
- A minimal chat path: a request reaches Planning and gets a plain reply with no tools and no saved plan (US6.2 in part)
- Verification path: open the app, sign in on the sign-in page (Screen 1), send one message in a minimal chat page at `/chat` (one message box, one reply area, no plan), and see the reply. This path is what the Construction Verification Command exercises.
- Sign-in destination: after a successful sign-in, U1 sends the traveller to `/chat`. When U3 lands, the destination becomes the full query page (Screen 2) at the same address, so the verification path does not change.
- Application shell (owned by U1): the Spring Boot entry point, the daily purge scheduler, and the observability wiring for NFR12 and NFR14. The scheduler calls a `PurgeOperation` interface (one method: `purgeExpired(cutoffUtc)`), which each owning component registers. U1 defines the interface; U3 registers its purge for Plan and Conversation (AC7.1.1, A-4).
- Conversation persistence: the minimal chat stores each conversation in the Conversation entity from `components.md` (conversationId, ownerUserId, createdAt, messages), so U3 extends the same table rather than replacing it.
- Scope: enough to run the whole way through (login, chat, reply). Verified by the intent's Construction Verification Command, then the human's skeleton checkpoint.

### U2 `u2-identity`
- Admin creates accounts; unique username and email (US1.1, AC1.1.1 to AC1.1.4), written through U1's user store → **U2 depends on U1** (U1 owns `app_user`; U2 writes accounts through it)
- Password change for a traveller (US1.4, AC1.4.2, AC1.4.3)
- Sign-out is in U1 (`/logout`, AC1.2.4), not U2, because token revocation belongs with token validation (contract C5)
- The `app_user` table is owned by U1, because sign-in reads it (moved from U2 in Functional Design). **U1 does NOT depend on U2 for any sign-in path.** U1 reads `app_user` directly as its own table; U2 writes to it through U1's user store. The dependency direction is U2 → U1 only.
- Account screen (Screen 6)

## Dependency direction (declared)

- **U1 `u1-walking-skeleton`**: owns `app_user`, `token_revocation`, `conversation` (skeleton). Reads `app_user` at sign-in. Depends on nothing.
- **U2 `u2-identity`**: writes accounts through U1's user store (C5). Depends on U1 only.
- **U3 `u3-planning`**: depends on U1 (C5 token validation), U4 (C7 knowledge retrieval), U5 (C8 online info).
- **U4 `u4-knowledge`**: depends on U2 (C6 administrator role check).
- **U5 `u5-external-info`**: depended on by U3 (C8). Depends on nothing internal.

The graph stays acyclic: U1 → nothing; U2 → U1; U3 → U1, U4, U5; U4 → U2; U5 → nothing.

### U3 `u3-planning`
- Plan generation from a request, including destination check and minimum hotel rating (US2.1, AC2.1.2, AC5.2.1)
- Knowledge use in plans (US2.2 through Knowledge internal retrieval)
- Conversation context and New conversation (US2.3)
- Save plans (US2.4); saved plan list and search (US3.2, US3.3); owner-only plan details with availability and reviews (US3.1, US3.4)
- Chat history (US2.3, Screen 5)
- Retention: daily purge of its own plans and conversations (US7.1, A-4)
- Unavailable sections: each plan tab shows "Unavailable right now" with the reason when a source fails (US5.4 display)
- Screens 2, 3, and 5

### U4 `u4-knowledge`
- Document load, replace, delete (US4.1, US4.3, AC4.1.1 to AC4.1.3)
- Administrator test retrieval with top k (US4.2, AC4.2.1, AC4.2.2)
- Internal retrieval for Planning (US2.2)
- Knowledge base screen (Screen 4, US6.3)

### U5 `u5-external-info`
- Weather, hotel (city and minimum rating), and attraction adapters (US5.1, US5.2, US5.3)
- Independent failure per source, with partial results (US5.4)

## Implementation notes
- Likely repos: one repository, with one package per unit under the Spring Boot application (`.../travel/u1/`, `.../u2/`, and so on). Repo layout is confirmed in Build.
- Each unit has its own tests (test-after, team practice). Coverage floor of 80% line coverage applies per unit and for the whole application.
- U1 must not depend on U2 for any sign-in path. Its accounts are seeded by a test fixture until U2 lands.
- The minimum hotel rating control and the rating range (1 to 5, default 4) are design choices awaiting confirmation (see mockups).
