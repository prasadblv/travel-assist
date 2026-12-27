# Bolt Plan: Spring AI Travel Assistant

> Stage: Delivery Planning. A **Bolt** is one build pass over one unit of work, ending in something that runs. A **walking skeleton** is the first Bolt: the smallest slice that runs end to end through every part it touches.
> Built from `components.md` (Domain Design) and `unit-of-work.md` with `unit-of-work-dependency.md` (Units Generation).
> Answers: Q1 A (thin end-to-end slice first), Q2 A (no formal scoring; order by dependencies and risk), Q3 A (one unit per Bolt), Q4 A (Bolts with no dependency between them may run in parallel), Q5 A (each outside dependency settled before the Bolt that uses it), Q6 A (external services first), Q7 A (one unit at a time in Construction).

## Bolt sequence

| Order | Bolt | Unit | Walking skeleton | Depends on Bolts |
|---|---|---|---|---|
| 1 | B1 | U1 `u1-walking-skeleton` | Yes | none |
| 2 | B2 | U2 `u2-identity` | No | B1 |
| 3 | B3 | U5 `u5-external-info` | No | none (can run with B2 if parallel is enabled) |
| 4 | B4 | U4 `u4-knowledge` | No | B2 |
| 5 | B5 | U3 `u3-planning` | No | B1, B2, B3, B4 |

## Bolt entries

### B1: Walking skeleton (U1)
- **Included unit:** `u1-walking-skeleton`
- **Walking skeleton:** yes. It is the first unit in the dependency order and is built and verified before any other Bolt.
- **Definition of Done:**
  - Sign-in with a seeded account returns a token (US1.2, US1.3).
  - Passwords are stored as BCrypt hashes (US1.4).
  - A message sent on `/chat` gets a reply, with no plan and no tools (US6.2 in part).
  - Sign-out ends the token at once (AC1.2.4).
  - The daily purge scheduler starts and calls the `PurgeOperation` interface, with nothing registered yet.
  - Tests for the layer, test-after, and the 80% line-coverage floor are met.
  - The Construction Verification Command runs the whole path (see the verification question below).
- **Confidence hypothesis:** a user can sign in and get a reply end to end, with the module boundaries from Domain Design in place.
- **Expected demo:** sign in on the sign-in page, send "Hello" on `/chat`, see a reply, then sign out.

### B2: Identity (U2)
- **Included unit:** `u2-identity`
- **Walking skeleton:** no.
- **Definition of Done:**
  - An administrator creates an account, and duplicates are refused with the field named (AC1.1.1 to AC1.1.4).
  - A traveller changes their password (AC1.4.2, AC1.4.3).
  - The Account screen works (Screen 6).
  - Tests as for B1.
- **Confidence hypothesis:** the account rules hold for both roles, and the 403 refusals work for travellers.
- **Expected demo:** an administrator creates an account; a traveller signs in with it and changes the password.

### B3: External information (U5)
- **Included unit:** `u5-external-info`
- **Walking skeleton:** no.
- **Definition of Done:**
  - Weather, hotels (city and minimum rating), and attractions each return data or an unavailable section (US5.1 to US5.4).
  - Each adapter has its own timeout and failure result.
  - Booking.com rate limits and cost (OQ-2) are settled before this Bolt's hotel adapter is built.
  - Tests as for B1, including a test where each source fails in turn.
- **Confidence hypothesis:** one failing source never stops a plan, and the three sources can be called within the plan latency targets (NFR4).
- **Expected demo:** a call to each adapter, with one source switched off, showing the other two still return data.

### B4: Knowledge (U4)
- **Included unit:** `u4-knowledge`
- **Walking skeleton:** no.
- **Definition of Done:**
  - Administrators load, replace, and delete documents (US4.1, US4.3).
  - Documents are embedded at 1,536 dimensions into `knowledge_custom` (AC4.1.3).
  - Test retrieval returns top k with scores, default 5, maximum 20 (AC4.2.1); travellers get 403 (AC4.2.2).
  - Internal retrieval works for a traveller's plan (US2.2).
  - The Knowledge base screen works (Screen 4).
  - Tests as for B1.
- **Confidence hypothesis:** retrieval returns the right documents within the latency targets (NFR2, NFR6), and the embedding success rate meets NFR3.
- **Expected demo:** an administrator loads a Paris guide and runs a test query that returns it first.

### B5: Planning (U3)
- **Included unit:** `u3-planning`
- **Walking skeleton:** no. It is the last Bolt, because it depends on every other unit.
- **Definition of Done:**
  - Full plan generation with destination check and minimum hotel rating (US2.1, AC2.1.2, AC5.2.1).
  - Knowledge used in plans (US2.2), and conversation context with New conversation (US2.3).
  - Plans saved, listed, searched, and opened for the owner only (US2.4, US3.1 to US3.4).
  - Plan details with availability and reviews, or "none found" until the source is confirmed (US3.4).
  - Chat history (Screen 5), and the 30-day purge registered with `PurgeOperation` (US7.1).
  - Plan generation within NFR1 (P95 under 2 seconds).
  - Tests as for B1, plus the owner-only check on every plan route.
- **Confidence hypothesis:** the full travel flow works end to end and no user can see another user's plans.
- **Expected demo:** a travel request produces a plan with weather, hotels, and attractions; the plan is saved and shows in Your plans for its owner only.

## Gates

- After each Bolt: the Bolt's Definition of Done is checked and the human approves the checkpoint.
- After B1: the human's skeleton checkpoint approval is required before B2 starts (team practice).
