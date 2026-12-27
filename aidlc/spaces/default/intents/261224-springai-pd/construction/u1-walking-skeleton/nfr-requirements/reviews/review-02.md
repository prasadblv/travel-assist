## Review

**Reviewer:** aidlc-architecture-reviewer-agent
**Iteration:** 2

**Prior findings**

| ID | Now | Severity | Note |
| --- | --- | --- | --- |
| R-01 | Fixed | Minor | Tech-stack row now names Spring Boot 4.1.x, matching requirements.md. The stale Q1 answer text is raised as R-16. |
| R-02 | Still applies | Minor | Probes now sit on a separate management port, which resolves the kubelet problem. BR1.5 and S1.2 still say every endpoint except login needs a token, with no exemption for the management port. |
| R-03 | Fixed | Minor | The yaml block now runs through BR6.3, and all rules sit inside it. |
| R-04 | Fixed | Minor | BR1.11 and R1.3 now say a key change, not a restart, ends tokens. No test for the unchanged-key case is named. |
| R-05 | Fixed | Minor | C12 gives U1 the skeleton conversation table and U3 the takeover from B5. BR6.2 is consistent. |
| R-06 | Fixed | Minor | S1.8 and the tech-stack edge row state TLS 1.2 or later and HTTP/2. No deployment check is named. |
| R-07 | Still applies | Minor | O1.6 says NFR14 is partly met, but traceability.json still marks NFR14 OK. |
| R-08 | Still applies | Minor | traceability.json still marks NFR4 N/A, while its target says it is deferred to u5-external-info. |
| R-09 | Fixed | Minor | The functional error table has a 503 DATABASE_UNAVAILABLE row, BR1.13 is added, and R1.2 cites both. Read-path behaviour is raised as R-15. |
| R-10 | Fixed | Minor | S1.11 now states the strength rule. Whether fixture passwords are checked is still open, raised as R-19. |
| R-11 | Fixed | Minor | The [Answer] fields in nfr-requirements-questions.md are filled with A. |
| R-12 | Fixed | Minor | S1.13 records brute-force exposure as accepted, and S1.12 sets BCrypt cost 12. |
| R-13 | Fixed | Minor | BR1.11 sets a 60-second skew allowance. BR1.4 does not reference it, raised as R-21. |
| R-14 | Still applies | Minor | The OTLP exporter is named with Java 1.16, but the collector or backend endpoint and its owner are still not stated. |

**New findings**

| ID | Severity | Location | Finding | Required action |
| --- | --- | --- | --- | --- |
| R-15 | Major | aidlc/spaces/default/intents/261224-springai-pd/construction/u1-walking-skeleton/functional-design/rules.md > BR1.4 and BR1.13; functional-spec.md > Errors | Every authenticated request reads TokenRevocation, but no rule says what a request gets when that read fails because the database is down. BR1.13 covers only writes, so a developer must guess between refusing, failing closed, or serving the request. | State the response for a failed revocation lookup, for example 503 DATABASE_UNAVAILABLE with fail-closed behaviour, add it to BR1.4 or BR1.13, and add a row to the Errors table. |
| R-16 | Minor | aidlc/spaces/default/intents/261224-springai-pd/construction/u1-walking-skeleton/nfr-requirements/nfr-requirements-questions.md > Q1 | Q1 option A and its answer still read Spring Boot 3, while tech-stack-decisions.md and requirements.md say 4.1.x. | Correct the Q1 option A text to Spring Boot 4.1.x, or record the correction against the answer. |
| R-17 | Minor | aidlc/spaces/default/intents/261224-springai-pd/construction/u1-walking-skeleton/nfr-requirements/performance-requirements.md > P1.1, P1.2, and the Notes | The notes cite the functional spec's Workflow 1 and 4 response times, but functional-spec.md has none. The 500 ms sign-in figure cites NFR7, which is the 800 ms travel-details target. | Remove the false source. State the 500 ms and 200 ms figures as unit-owned targets, or trace them to a requirement. |
| R-18 | Minor | aidlc/spaces/default/intents/261224-springai-pd/construction/u1-walking-skeleton/nfr-requirements/traceability.json > NFR15, FR6.1, FR6.2 | NFR15 is marked OK, but row-level security is deferred to U3 in security-requirements.md. FR6.1 and FR6.2 point to the security and performance files, and neither covers the sign-in page or the chat UI. | Mark NFR15 partial and name the row-level security deferral to U3. Retarget FR6.1 and FR6.2 to the rules or spec that cover them. |
| R-19 | Minor | aidlc/spaces/default/intents/261224-springai-pd/construction/u1-walking-skeleton/nfr-requirements/security-requirements.md > S1.11; functional-design/rules.md; functional-spec.md > Errors | PASSWORD_RULE is cited but has no row in the functional error table and no rule in rules.md. S1.11 cites FR1.3, which names no rule. The file also does not say whether BR1.10 fixture passwords must pass the check. | Add the PASSWORD_RULE row and a rule in rules.md, cite A-5 and the stories, and state whether fixture passwords are checked. |
| R-20 | Minor | aidlc/spaces/default/intents/261224-springai-pd/construction/u1-walking-skeleton/nfr-requirements/reliability-requirements.md > R1.4; scalability-requirements.md > SC1.3 | With replicaCount above one, the daily purge runs in every replica. No single-runner guard or idempotence statement is given. | State that the purge is idempotent, or that it runs on one replica at a time through a lock. |
| R-21 | Minor | aidlc/spaces/default/intents/261224-springai-pd/construction/u1-walking-skeleton/functional-design/rules.md > BR1.4 and BR1.11 | BR1.11 allows 60 seconds of clock skew, but BR1.4's logic tests now > expiry with no allowance, so the two rules disagree on expiry. | Add the allowance to BR1.4's logic and say whether it applies only to expiry. |
| R-22 | Minor | aidlc/spaces/default/intents/261224-springai-pd/construction/u1-walking-skeleton/nfr-requirements/reliability-requirements.md > R1.5; tech-stack-decisions.md > Health probes | The management port serves unauthenticated probes, but no requirement says it is excluded from the Service and ingress or restricted by a NetworkPolicy. | Add a requirement that the management port is not exposed through the Service or ingress, and restrict it to the kubelet with a NetworkPolicy. |

**Verdict:** READY

### Findings

| ID | Severity | Location | Finding | Required action | Status |
|---|---|---|---|---|---|
| - | - | - | No findings | No action required | Resolved |
