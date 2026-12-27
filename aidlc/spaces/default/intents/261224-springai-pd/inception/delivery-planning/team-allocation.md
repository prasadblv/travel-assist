# Team Allocation: Spring AI Travel Assistant

> Stage: Delivery Planning. A **mob** is the group that builds one Bolt together.
> Team formation (stage 1.5) was skipped for the classic scope, so the AI developer agent (aidlc-developer-agent) plans every Bolt. The human reviews each checkpoint.

## Allocation

| Bolt | Unit | Built by | Reviewed by | Human checkpoint |
|---|---|---|---|---|
| B1 (walking skeleton) | `u1-walking-skeleton` | aidlc-developer-agent | aidlc-quality-agent (test strategy) | Required before B2 |
| B2 | `u2-identity` | aidlc-developer-agent | aidlc-quality-agent | Approval at Bolt end |
| B3 | `u5-external-info` | aidlc-developer-agent | aidlc-quality-agent; aidlc-devsecops-agent for provider keys | Approval at Bolt end |
| B4 | `u4-knowledge` | aidlc-developer-agent | aidlc-quality-agent | Approval at Bolt end |
| B5 | `u3-planning` | aidlc-developer-agent | aidlc-quality-agent; aidlc-devsecops-agent for the owner-only check | Approval at Bolt end |

## Notes

- Only one Bolt is built at a time (Q7 A), so one developer agent is planned throughout.
- Parallel Bolts (B2 and B3) are allowed by the dependency graph (Q4 A), and the Bolt plan notes this. Construction runs serially unless the human chooses the parallel mode.
- The human is the approver at every checkpoint. The AI team does not approve its own work.
- When the team grows (for example a second developer), this table is the place to assign people to Bolts.
