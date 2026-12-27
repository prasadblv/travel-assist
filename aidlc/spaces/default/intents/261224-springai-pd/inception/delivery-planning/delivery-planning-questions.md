# Delivery Planning Questions

These questions decide the order in which the five units are built. A **Bolt** is one build pass over a piece of the work, ending in something that runs. Pick one letter per question, or write your own answer under X.

## Q1. What should be built first?

A. A thin end-to-end slice first (the walking skeleton), then the riskiest parts, then the rest (Recommended; matches the team practice)
B. The riskiest parts first, with no thin slice
C. The most valuable parts first
X. Other (please specify)

[Answer]: A

## Q2. Should the work be scored with a formal model?

A. No. Order by dependencies and risk (Recommended for five units)
B. Yes. Score each unit with WSJF (value and urgency divided by size, so higher scores build first)
X. Other (please specify)

[Answer]: A

## Q3. How big should one Bolt be?

A. One unit of work per Bolt (Recommended)
B. Several related units bundled into one Bolt
C. Thin slices that cut across units
X. Other (please specify)

[Answer]: A

## Q4. Can Bolts be built at the same time?

A. Yes, where the dependencies allow it (Recommended, matches the units answer)
B. No, one at a time
X. Other (please specify)

[Answer]: A

## Q5. When should outside dependencies be settled?

These are the Booking.com rate limits and cost (OQ-2), the source for availability and reviews in plan details, and the API keys for OpenWeatherMap, Booking.com, and Google Places.

A. Settle each one before the Bolt that uses it starts (Recommended)
B. Settle all of them before any Bolt starts
X. Other (please specify)

[Answer]: A

## Q6. What worries you most, so it is tackled early?

A. Connecting to the external services (OpenAI, Qdrant, the three online sources) (Recommended; the walking skeleton covers this first)
B. The plan generation quality and response time (NFR1, NFR7)
C. Access control, so no user sees another user's plans
X. Other (please specify)

[Answer]: A

## Q7. How should the units be built inside Construction?

A. One unit at a time, each through its design and code steps, with a check after each unit (Recommended)
B. Each design step for all units first, then the code for all units
X. Other (please specify)

[Answer]: A
