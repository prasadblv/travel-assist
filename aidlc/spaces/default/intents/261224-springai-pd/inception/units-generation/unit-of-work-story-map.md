# Unit Story Map: Spring AI Travel Assistant

> Stage: Units Generation. Each row names the Unit(s) that implement part of the story. Format: `| Story | Unit ID | Directory |`. Several Units in one cell are separated by `;`.

| Story | Unit ID | Directory |
|---|---|---|
| US1.1 | U2 | u2-identity |
| US1.2 | U1; U2 | u1-walking-skeleton; u2-identity |
| US1.3 | U1 | u1-walking-skeleton |
| US1.4 | U1; U2 | u1-walking-skeleton; u2-identity |
| US2.1 | U3 | u3-planning |
| US2.2 | U4; U3 | u4-knowledge; u3-planning |
| US2.3 | U3 | u3-planning |
| US2.4 | U3 | u3-planning |
| US3.1 | U3 | u3-planning |
| US3.2 | U3 | u3-planning |
| US3.3 | U3 | u3-planning |
| US3.4 | U3 | u3-planning |
| US4.1 | U4 | u4-knowledge |
| US4.2 | U4 | u4-knowledge |
| US4.3 | U4 | u4-knowledge |
| US5.1 | U5 | u5-external-info |
| US5.2 | U5 | u5-external-info |
| US5.3 | U5 | u5-external-info |
| US5.4 | U5 | u5-external-info |
| US6.1 | U1 | u1-walking-skeleton |
| US6.2 | U1; U3 | u1-walking-skeleton; u3-planning |
| US6.3 | U4 | u4-knowledge |
| US7.1 | U3 | u3-planning |

## Notes

- US3.4 availability and reviews values: no data source is named in the requirements. Until one is confirmed, U3 returns "none found" for both fields, so the story is buildable and testable now. A confirmed source is added to U3's row, and to U5 if it is an online source.
- Traceability: `traceability.json` names one target per story, the primary Unit. Where a story has two Units in this table, the second Unit is the one that renders a screen or state the first does not.
- US6.2 is split: U1 builds the minimal chat, and U3 builds the full query page and plan display.
- Every story has at least one Unit. No story is handled outside Construction, so no `none` rows.
- Screens: Screen 1 and the sign-in page are in U1; Screen 6 is in U2; Screens 2, 3, and 5 are in U3; Screen 4 is in U4. Every screen in `mockups.md` has a Unit.
