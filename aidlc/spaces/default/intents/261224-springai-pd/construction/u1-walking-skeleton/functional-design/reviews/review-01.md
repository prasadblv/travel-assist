## Review

**Reviewer:** aidlc-architecture-reviewer-agent
**Iteration:** 1

**Prior findings**

None.

**New findings**

| ID | Severity | Location | Finding | Required action |
|---|---|---|---|---|
| R-01 | Major | aidlc/spaces/default/intents/261224-springai-pd/construction/u1-walking-skeleton/functional-design/rules.md > BR1.1 (trigger only); functional-spec.md (no workflow) | Q4 (test accounts from a fixture) is not realised in any rule or workflow. The only mention is the phrase "skeleton fixture" in BR1.1's trigger. Nothing says which accounts exist (one Traveller and one Administrator per the Q4 answer), when they are created, whether they are idempotent, where their passwords come from, or whether the fixture is disabled outside development. The verification path (sign in, then chat) cannot run without these accounts. | Add a rule and a short workflow for the test fixture: accounts and roles, trigger (startup, development profile only), idempotency, and the credential source (configuration or environment, never hard-coded, per the Security guardrail). |
| R-02 | Major | functional-spec.md > Workflow 1 step 4, Workflow 2 step 4, Workflow 3 step 3, Screens | Q2 keeps the token in page memory and clears it on reload, but the spec never says how the token reaches `/chat` after sign-in (client-side route in the same page session, or a full navigation that would lose the token). It also does not say what the UI does on 401 TOKEN_INVALID, although AC1.2.3 requires the user to be asked to sign in again. A developer must guess the navigation model. | State that `/chat` is a client-side route that keeps the in-memory token, or describe the hand-over. State that a reload returns the visitor to the sign-in page (BR6.1). State that any 401 TOKEN_INVALID or TOKEN_MISSING returns the visitor to the sign-in page with a message. |
| R-03 | Major | entities.md > User (owner note: "U1 reads it at sign-in"); contract-summary.md C12 and dependency line; unit-of-work.md U1 ("U1 must not depend on U2 for any sign-in path") | U1's login reads `app_user`, which U2 owns, but the dependency graph says "U1 depends on nothing", and unit-of-work says U1 must not depend on U2 on any sign-in path. The design has an undeclared read dependency on U2's table, and the fixture from R-01 would write to a U2-owned table before U2 lands. The boundary is inconsistent across the artifacts. | Decide and record one model: either U1 reads through a U1-owned lookup port that the fixture backs until U2 lands, or U1 declares a dependency on U2 and the dependency graph is updated. Update entities.md, the contract summary, and unit-of-work.md to match before Code Generation. |
| R-04 | Minor | rules.md > BR6.2; functional-spec.md > Workflow 4 step 3 and Errors table | The branch where a `conversationId` is supplied is not specified. It may be unknown or owned by another user. The contract defines 403 NOT_OWNER for this case, but neither the rule nor the error table covers it, and the "no conversationId creates a new conversation" branch alone leaves the other case to guesswork. | Add the supplied-conversationId branch: owned by the caller continues the conversation; owned by another user returns 403 NOT_OWNER; unknown returns the agreed not-found response. Add these to the Errors table. |
| R-05 | Minor | traceability.json > coverage for AC6.2.1 and AC1.2.1 | AC6.2.1 is marked "OK" against BR6.2, but BR6.2 covers only the skeleton reply, and the criterion (plan shown on the query page) is owned by U3. AC1.2.1's destination ("the query page") is handed to U3 in the unit-of-work but is not recorded as a handoff. Marking these OK overstates U1's coverage. | Mark AC6.2.1 as partial, with the plan-display remainder handed to U3. Record the query-page destination of AC1.2.1 as a handoff to U3, with the interim destination `/chat`. |
| R-06 | Minor | functional-spec.md > Token state machine; rules.md > BR1.7, BR1.8 | The state machine has no transition for a credential change (AC1.4.3, owned by U2) or for a role change while a token is still valid. It also does not say what happens when logout is called on an already revoked token, and the BR1.8 trigger "(or any sign-out)" has no matching logic. | Decide and state whether a password change revokes the user's existing tokens, or whether the 60-minute window is accepted explicitly. Define logout on an already revoked token (idempotent 204 or 401). Remove "or any sign-out" from BR1.8, or state the logic for it. |
| R-07 | Minor | functional-design-questions.md (Q1 to Q5 `[Answer]:` lines) | Every `[Answer]:` tag is blank, while rules.md and functional-spec.md cite "Q1 A" to "Q5 A" as the basis for the design. The answers cannot be checked against the record. | Record the chosen letter after each `[Answer]:` tag so each rule's citation resolves. |
| R-08 | Minor | rules.md > BR1.2, BR1.4; entities.md > TokenRevocation | Token signing key management is not stated. BR1.4 checks the signature, but the key source, rotation on restart, and clock-skew tolerance for the expiry check are not given. | State where the signing key comes from (configuration or secret store, never hard-coded), what happens on restart or rotation, and the clock-skew tolerance used by the expiry check. |

**Verdict:** NOT-READY

Summary: The coverage is largely sound and the rules match Q1, Q3, and Q5. Three Major gaps block implementation without guessing: the Q4 test-fixture accounts are not specified, the token hand-over from sign-in to `/chat` under in-memory storage is not described, and U1's read of the U2-owned `app_user` table contradicts the "U1 depends on nothing" boundary.

### Findings

| ID | Severity | Location | Finding | Required action | Status |
|---|---|---|---|---|---|
| - | - | - | No findings | No action required | Resolved |
