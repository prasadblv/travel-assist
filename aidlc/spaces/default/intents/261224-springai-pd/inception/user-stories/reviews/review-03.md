## Review

**Verdict:** READY
**Reviewer:** aidlc-product-lead-agent
**Date:** not supplied in the dispatch brief (no `Date for this review:` line was given, so no date is recorded)
**Iteration:** 2
**Verdict Dictated:** no

### Findings

| ID | Severity | Location | Finding | Required action | Status |
|---|---|---|---|---|---|
| R-01 | Major | aidlc/spaces/default/intents/261224-springai-pd/inception/user-stories/traceability.json > FR4.2 | FR4.2 (plan details including availability and reviews, `GET /api/v1/travel/details`) is traced to US3.3, but US3.3 covers only status and available dates. Reviews and the details endpoint appear in no acceptance criterion. | Add a story or acceptance criteria for plan details including reviews, or re-trace FR4.2 to a story that covers it. | Resolved (reviewer) |
| R-02 | Major | aidlc/spaces/default/intents/261224-springai-pd/inception/user-stories/stories.md > US5.4 | FR5.4 requires the plan to return with any failed tool section marked unavailable. US5.4 has one criterion, for the weather source only. Hotel and attraction failures are untested, yet traceability marks FR5.4 as OK. | Add criteria for hotel and attraction source failure, and for a failure of all sources. | Resolved (reviewer) |
| R-03 | Minor | aidlc/spaces/default/intents/261224-springai-pd/inception/user-stories/stories.md > US4.1 (traces FR3.2) | FR3.2 (embedding with `text-embedding-3-small`, 1,536 dimensions, stored in collection `knowledge_custom`) is covered in name only. No criterion checks the model, dimensions, or collection. | Add a criterion that a loaded document is stored with the required embedding and collection, and that a load which fails embedding is reported. | Unresolved |
| R-04 | Major | aidlc/spaces/default/intents/261224-springai-pd/inception/user-stories/stories.md > AC2.2.1 | "The plan cites or reflects that knowledge" is not a pass/fail test. QA cannot decide whether a plan "reflects" a document. | Replace with a checkable outcome, for example: given a seeded document for destination X, the plan contains a named fact or source reference from that document. | Resolved (reviewer) |
| R-05 | Major | aidlc/spaces/default/intents/261224-springai-pd/inception/user-stories/stories.md > US1.1, US1.2 (traces FR1.3) | FR1.3 requires BCrypt password storage and a strength check when a password is set. No story covers password change or reset, and no criterion checks BCrypt storage. FR1.3 is covered in name only. | Add a story for setting or changing a password, and add a criterion that the stored value is a BCrypt hash, not the plain password. | Resolved (reviewer) |
| R-06 | Major | aidlc/spaces/default/intents/261224-springai-pd/inception/user-stories/stories.md > US7.1 (AC7.1.1, AC7.1.2) | The 30-day deletion criteria say "it is deleted" but do not settle hard versus soft delete (open question OQ-1) or the retention job schedule. The criteria cannot be fully tested until OQ-1 is resolved. | Resolve OQ-1 or state the delete mode the criteria assume, and state how often the retention job runs, with a verifiable time bound. | Resolved (reviewer) |
| R-07 | Minor | aidlc/spaces/default/intents/261224-springai-pd/inception/user-stories/stories.md > US2.3 (AC2.3.2) | FR2.3 says a user's conversation history is used as context for that user's requests, but AC2.3.2 says earlier conversations are not used for a new conversation. The boundary between a conversation and the user's history is unclear. | State whether earlier conversations are used across the user's conversations, and correct AC2.3.2 or FR2.3 to match. | Unresolved |
| R-08 | Minor | aidlc/spaces/default/intents/261224-springai-pd/inception/user-stories/stories.md > US4.2 (AC4.2.1) | "Top matches" does not state k, so the test has no fixed expected count. | Specify the default k and what happens when fewer documents exist. | Resolved (reviewer) |
| R-09 | Minor | aidlc/spaces/default/intents/261224-springai-pd/inception/user-stories/stories.md > US5.2 (AC5.2.1) | FR5.2 requires hotel search by city and rating. The criterion checks only that ratings are listed, with no city or rating filter. | Add a criterion for the city and rating filter. | Resolved (reviewer) |
| R-10 | Minor | aidlc/spaces/default/intents/261224-springai-pd/inception/user-stories/stories.md > (no story) | FR2.2 fixes the planning order (intent classification, retrieval, generation, tool calls, return). No story or criterion covers this order. Covered in name only for the ordering part. | Add a criterion, or confirm the order is a design-stage concern and record it as such. | Unresolved |
| R-11 | Minor | aidlc/spaces/default/intents/261224-springai-pd/inception/user-stories/stories.md > US1.3, US3.1, US4.1, US4.2 | Refusal outcomes say "refused" with no status or message. QA cannot tell whether a 401 or 403 is expected. | State the expected refusal response for unauthenticated and unauthorised calls. | Resolved (reviewer) |
| R-12 | Minor | aidlc/spaces/default/intents/261224-springai-pd/inception/user-stories/stories.md > US1.1 | Token expiry and sign-out are not covered anywhere, although FR1.2 issues a signed JWT. Expiry behaviour changes what protected-access tests expect. | Add a criterion for token expiry (refused and redirected to sign-in) or record it as out of scope. | Resolved (reviewer) |
| R-13 | Minor | aidlc/spaces/default/intents/261224-springai-pd/inception/user-stories/traceability.json > NFR1 to NFR15 | All 15 NFRs are marked Deferred to nfr-requirements, which is acceptable per the traceability plan. NFR15 row-level security is user-visible (users see only their own plans), and no story criterion checks that outcome, only the API-level refusal. | Confirm that US3.1 and US3.2 criteria are sufficient for the user-visible part, and note the deferred database enforcement. | Resolved (reviewer) |
| R-14 | Minor | aidlc/spaces/default/intents/261224-springai-pd/inception/user-stories/stories.md > (all stories) | Stories do not cite their FR IDs inline. Traceability exists only in traceability.json, so a reader of stories.md cannot check the mapping without it. | Add the FR IDs to each story's header or trace line. | Resolved (reviewer) |
| R-15 | Minor | aidlc/spaces/default/intents/261224-springai-pd/inception/user-stories/stories.md > US1.1 AC1.1.3 and US1.4 AC1.4.2; aidlc/spaces/default/intents/261224-springai-pd/inception/requirements-analysis/requirements.md > FR1.3 | R-01: The "password-strength check" has no defined rule. AC1.1.3 and AC1.4.2 can be tested only by guessing where pass and fail lie. | State the strength rule concretely (minimum length, required character classes, or a named policy) in FR1.3, and reference it from AC1.1.3 and AC1.4.2. | Unresolved |
| R-16 | Major | aidlc/spaces/default/intents/261224-springai-pd/inception/user-stories/stories.md > US7.1 AC7.1.1 and AC7.1.2 | R-02: The boundary is untested. AC7.1.1 covers 31 or more days and AC7.1.2 covers fewer than 30, so a record created exactly 30 days ago has no stated outcome. "Days" is also not tied to a clock or time zone. | State whether a record exactly 30 days old is kept or deleted, and define how age is measured (timestamp, time zone). Add that boundary as a criterion. | Resolved (reviewer) |
| R-17 | Minor | aidlc/spaces/default/intents/261224-springai-pd/inception/requirements-analysis/requirements.md > OQ-1 and Assumptions | R-03: Story US7.1 relies on assumption A-4 (hard delete), but A-4 exists only in stories.md. requirements.md still lists OQ-1 as open and has no A-4. | Add A-4 to the requirements assumptions and mark OQ-1 as resolved by assumption, pending the human's confirmation. | Unresolved |
| R-18 | Minor | aidlc/spaces/default/intents/261224-springai-pd/inception/user-stories/stories.md > US1.2 AC1.2.1 | R-04: Token lifetime and expiry are not stated, so an expired-token refusal cannot be tested. | State the token lifetime and what an expired token returns, and add a criterion for it under US1.3. | Resolved (reviewer) |
| R-19 | Minor | aidlc/spaces/default/intents/261224-springai-pd/inception/user-stories/stories.md > US1.1 | R-05: Creating an account with a username or email that already exists is not covered. | Add a criterion stating the refusal and its message. | Resolved (reviewer) |
| R-20 | Minor | aidlc/spaces/default/intents/261224-springai-pd/inception/user-stories/stories.md > US4.2 AC4.2.1 and US5.2 AC5.2.1 | R-06: The number of top matches (top-k) is not stated, and FR5.2's rating filter is not reflected in AC5.2.1, so QA cannot check the result count or the rating filter. | State the default k and the rating filter behaviour, and reference them in the criteria. | Resolved (reviewer) |
| R-21 | Minor | aidlc/spaces/default/intents/261224-springai-pd/inception/user-stories/traceability.json > coverage; stories.md story headings | R-07: Stories do not cite FR IDs, so traceability.json is the only link. All NFRs are Deferred, including NFR15 (owner-only access enforced by row-level security). Story coverage of owner-only access is functional only. | Put FR references in each story heading, and note in the traceability record that NFR15 is verified at nfr-requirements, with US3.1 and US3.2 covering the functional check. | Unresolved |
| R-22 | Minor | aidlc/spaces/default/intents/261224-springai-pd/inception/user-stories/stories.md > US2.4 Save a plan | US2.4 has one criterion, the success case. A save that fails, or a plan saved under the wrong account, is not covered. | Add a criterion for a failed save (the traveller is told the plan was not saved) and state that a saved plan belongs only to the account that made it. | New |
| R-23 | Minor | aidlc/spaces/default/intents/261224-springai-pd/inception/user-stories/stories.md > US1.4 and Assumptions | Forgotten-password reset is not covered by any story, and the stories do not say it is out of scope. | Either add a reset story or state in the assumptions that reset is out of scope for this release. | New |

> R-01 Reviewer note: US3.4 now covers plan details with availability and reviews (AC3.4.1, AC3.4.2).

> R-02 Reviewer note: US5.4 now has criteria for weather, hotel, and attraction failure, and for all three failing (AC5.4.1 to AC5.4.4).

> R-03 Reviewer note: AC4.1.3 now checks 1,536 dimensions and the `knowledge_custom` collection. It still does not check the `text-embedding-3-small` model, and no criterion says a failed embedding is reported. Downgraded from Major.

> R-04 Reviewer note: AC2.2.1 now requires the plan to name at least one of the three seeded museums.

> R-05 Reviewer note: US1.4 covers BCrypt storage (AC1.4.1) and password change (AC1.4.3).

> R-06 Reviewer note: US7.1 and A-4 now state a hard delete run daily, measured in whole 24-hour periods in UTC. The human's confirmation of A-4 is still pending.

> R-07 Reviewer note: AC2.3.2 still says earlier conversations are not used for a new conversation, while FR2.3 in requirements.md says the user's history is used as context for that user's requests. The two must be made to agree.

> R-08 Reviewer note: AC4.2.1 now sets the default top-k at 5 with a maximum of 20. It does not yet say what happens when fewer documents exist.

> R-09 Reviewer note: AC5.2.1 now filters by city and a 4-star minimum.

> R-10 Reviewer note: FR2.2 fixes the planning order (intent classification, retrieval, generation, tool calls, return). No story or criterion covers it. Either add a criterion or record it as a design-stage concern.

> R-11 Reviewer note: The header now defines 401 for unauthenticated or expired tokens and 403 for lack of role or ownership.

> R-12 Reviewer note: AC1.2.1, AC1.2.3, AC1.2.4, and A-6 now cover token lifetime, expiry, and sign-out.

> R-13 Reviewer note: AC3.1.2 and AC3.2.2 cover the user-visible owner-only behaviour. Database enforcement stays deferred to nfr-requirements.

> R-14 Reviewer note: Each story group now has a `Covers:` line with its FR IDs. Per-story references are still missing; see R-21.

> R-15 Reviewer note: Stories now define the strength rule in A-5 (12 characters, at least one letter, at least one digit). FR1.3 in requirements.md still names no rule, and A-5 is not yet confirmed. Put the rule in FR1.3 and reference it from AC1.1.3 and AC1.4.2.

> R-16 Reviewer note: AC7.1.1 and AC7.1.2 settle the 30-day boundary: 30 or more whole days is deleted, fewer than 30 is kept. Age is measured in UTC.

> R-17 Reviewer note: A-4 exists only in stories.md. requirements.md still lists OQ-1 as open and has no A-4.

> R-18 Reviewer note: Token lifetime (60 minutes) and expired-token refusal are stated in AC1.2.1 and AC1.2.3.

> R-19 Reviewer note: AC1.1.4 covers duplicate usernames and emails.

> R-20 Reviewer note: Default top-k (AC4.2.1) and the hotel rating filter (AC5.2.1) are now stated in the criteria.

> R-21 Reviewer note: Individual stories (US1.1 to US7.1) do not carry their FR IDs in the heading or trace line. The traceability record is still the only per-story link.

### Summary

No Critical or Major findings are open. The revision closed all six previous Majors and most Minors. The open items are Minor: the FR2.3 conflict in AC2.3.2 (R-07), the unchecked planning order (R-10), and the requirement and assumption gaps (R-15, R-17). Each has a concrete fix that can be made before Functional Design.

Verdict: READY
