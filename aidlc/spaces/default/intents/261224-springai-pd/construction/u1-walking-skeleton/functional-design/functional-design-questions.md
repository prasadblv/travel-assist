# Functional Design Questions: U1 Walking Skeleton

These questions shape the first unit: sign-in, the token, and a minimal chat reply. Pick one letter per question, or write your own answer under X.

## Q1. What happens after repeated failed sign-ins?

A. Nothing extra in this release; each attempt is checked on its own (Recommended for the skeleton)
B. Lock the account for 15 minutes after 5 failed attempts
X. Other (please specify)

[Answer]: A

## Q2. Where does the browser keep the token?

A. In the page's memory for the session, sent as a Bearer header; cleared on sign-out or reload (Recommended)
B. In a secure, HTTP-only cookie set by the server
X. Other (please specify)

[Answer]: A

## Q3. What does the minimal chat reply say?

A. A fixed reply: "Planning will arrive in a later release." No model call (Recommended for the skeleton)
B. A real reply from the OpenAI chat model, with no tools
X. Other (please specify)

[Answer]: A

## Q4. How are the skeleton's test accounts created?

A. A development fixture creates one Traveller and one Administrator at startup (Recommended)
B. Accounts are inserted by hand in the database
X. Other (please specify)

[Answer]: A

## Q5. Where are skeleton conversations stored?

A. In the `conversation` table, in the shape from Domain Design, so U3 extends it (Recommended)
B. In memory only, so they are lost on restart
X. Other (please specify)

[Answer]: A
