# Units Generation Questions

These questions decide how the components from Domain Design are grouped into units of work. Pick one letter per question, or write your own answer under X.

Team practice (from `team.md`): a walking skeleton is built first, then the real features. The first unit must be the smallest working end-to-end slice.

## Q1. How should the units be grouped?

A. One unit per component: Identity, Planning, Knowledge, ExternalInfo (Recommended; matches the four components from Domain Design)
B. One unit for the walking skeleton, then units per feature area (accounts, planning, knowledge, online tools)
C. One unit for the whole application
X. Other (please specify)

[Answer]:

## Q2. Which unit should be first (the walking skeleton)?

A. Identity with sign-in, then a minimal Planning chat that answers without tools (Recommended; a thin login-to-chat slice that runs end to end)
B. Knowledge with document load and test retrieval
C. A minimal Planning chat with no login, for a faster first demo
X. Other (please specify)

[Answer]:

## Q3. Should units with no dependency between them be built in parallel?

A. Yes, where the dependency graph allows it (Recommended)
B. No, one unit at a time in a fixed order
X. Other (please specify)

[Answer]:

## Q4. How should the units be deployed?

A. One deployable application with all units (modular monolith, as in ADR-001) (Recommended)
B. Separate deployable applications per unit
X. Other (please specify)

[Answer]:

## Q5. How should the units talk to each other?

A. In-process calls through the module interfaces from Domain Design (Recommended for one deployable application)
B. HTTP calls between services
C. Messages through a queue
X. Other (please specify)

[Answer]:
