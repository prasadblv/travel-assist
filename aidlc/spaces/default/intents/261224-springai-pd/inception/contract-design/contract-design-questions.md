# Contract Design Questions

These questions decide the contracts the units must honour. Pick one letter per question, or write your own answer under X.

Context: the five units run as one Spring Boot application (Q4 A and Q5 A in Units Generation), so the boundaries between units are in-process module interfaces. The contracts that face outside the system are the REST API used by the browser (sign-in, chat, plans, knowledge base) and the calls to the three online sources (weather, Booking.com, Google Places).

## Q1. Which style should the public REST API use?

A. JSON over HTTPS with resource-style paths under `/api/v1` (Recommended)
B. JSON over HTTPS with action-style paths (for example `/api/v1/plan`)
X. Other (please specify)

[Answer]:

## Q2. How should the API report errors?

A. RFC 9457 Problem Details (`application/problem+json`), with one stable error code per refusal (Recommended; matches the 400, 401, 403, and 404 rules)
B. A simple JSON body with `message` and `status` fields only
X. Other (please specify)

[Answer]:

## Q3. How should a travel plan reply reach the browser?

A. One complete JSON response once the plan is ready (Recommended; simplest to test)
B. Streamed in parts as the assistant writes it (server-sent events)
X. Other (please specify)

[Answer]:

## Q4. How should lists (saved plans, conversations, documents, search results) be paged?

A. Cursor paging with `limit` (default 20, maximum 100) and a `nextCursor` value (Recommended)
B. Page numbers with `page` and `size`
C. No paging; return all items
X. Other (please specify)

[Answer]:

## Q5. How should the contracts be versioned?

A. Additive changes only within `/api/v1`; a breaking change means a new `/api/v2` path (Recommended)
B. Version in a request header only
X. Other (please specify)

[Answer]:
