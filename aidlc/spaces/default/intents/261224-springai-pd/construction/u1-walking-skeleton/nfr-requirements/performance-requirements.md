# Performance Requirements: U1 Walking Skeleton

> Unit: `u1-walking-skeleton`. Q4 A: no separate availability target for the skeleton; NFR4 applies to U5 only.

| ID | Requirement | Target | Measured by | Source |
|---|---|---|---|---|
| NFR1.1 (P1.1) | Sign-in responds | P95 under 500 ms (a guard set in this unit; no requirement names a sign-in target) | Request-duration metric for the login route | Workflow 1 in `functional-design/functional-spec.md` |
| NFR1.2 (P1.2) | Chat reply (fixed reply) responds | P95 under 200 ms (a guard set in this unit) | Request-duration metric for `/chat/messages` | Workflow 4 in `functional-design/functional-spec.md` (no model call) |
| NFR1.3 (P1.3) | Token check adds to each request | P95 under 10 ms (a guard set in this unit) | Request-duration metric minus handler time | BR1.4 in `functional-design/rules.md`: a local signature check and one revocation lookup |

Notes: these guards are set by this unit, not by the requirements. The NFR1 plan-generation target (P95 under 2 seconds) does not apply to the skeleton, because the skeleton returns a fixed reply. It applies from U3.
