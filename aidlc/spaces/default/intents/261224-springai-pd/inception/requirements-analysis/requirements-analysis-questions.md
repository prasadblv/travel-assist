# Requirements Analysis Questions

The spec leaves several choices open or contradicts itself. Pick one letter per question, or write your own answer under X.

## Q1. Which embedding provider should the knowledge base use?
The spec names OpenAI `text-embedding-3-small` as default and a local model as fallback. Their vector sizes differ (1,536 vs. the model's own size), so the choice sets the Qdrant collection size.

A. OpenAI `text-embedding-3-small` (1,536 dimensions)
B. A local embedding model (dimension set by the model chosen)
C. Undecided; keep an interface so either can be plugged in
X. Other (please specify)

[Answer]: A

## Q2. Which hotel-search provider?
The spec lists both Booking.com and Expedia without choosing one.

A. Booking.com
B. Expedia
C. Undecided; build behind an adapter so either can be used
X. Other (please specify)

[Answer]: A

## Q3. How do user accounts get created?

A. An administrator creates each account
B. Users register themselves with an email address
C. Both: administrators create accounts, and self-registration is off by default
X. Other (please specify)

[Answer]: A

## Q4. Can a user see plans created by other users?

A. No, each user sees only their own plans (matches row-level security in the spec)
B. Yes, all plans are visible to all users
C. Administrators can see all plans; users see only their own
X. Other (please specify)

[Answer]: A

## Q5. How long are travel plans and chat history kept?

A. 30 days, then deleted
B. One year, then deleted
C. Kept until the user deletes them
X. Other (please specify)

[Answer]: A

## Q6. What languages should the chat UI support?

A. English only
B. English plus one other language (say which)
C. Multiple languages, chosen by the user
X. Other (please specify)

[Answer]: A

## Q7. Is conversation history kept, or only the saved plans?

A. Keep full conversation history per user, so the agent can refer back to earlier messages
B. Keep only the saved travel plans, not the chat itself
C. Keep the chat for the current session only
X. Other (please specify)

[Answer]: A
