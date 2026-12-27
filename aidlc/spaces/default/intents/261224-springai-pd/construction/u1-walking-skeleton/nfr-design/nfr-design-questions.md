# NFR Design Questions: U1 Walking Skeleton

These questions choose the patterns that meet the NFR targets for the first unit. Pick one letter per question, or write your own answer under X.

## Q1. How should a failed database call be handled?

A. Fail fast: no automatic retry; return 503 DATABASE_UNAVAILABLE at once (Recommended; matches BR1.13 and R1.2)
B. Retry up to 3 times with a short back-off before failing
X. Other (please specify)

[Answer]: A

## Q2. How is the token's revocation status checked?

A. One lookup in PostgreSQL per request, with no cache (Recommended; keeps sign-out immediate on every replica, as SC1.2 requires)
B. A short in-memory cache of revocation results (for example 30 seconds)
X. Other (please specify)

[Answer]: A

## Q3. Should the skeleton use a circuit breaker around the database?

A. No circuit breaker in this unit; the database failure rule (BR1.13) is enough (Recommended)
B. Yes, a circuit breaker that opens after repeated database failures
X. Other (please specify)

[Answer]: A

## Q4. How should each request be logged?

A. One JSON log line per request: trace id, route, status, duration; no token, password, or message text (Recommended; matches O1.2)
B. Log the message text too, for debugging
X. Other (please specify)

[Answer]: A

## Q5. How should configuration reach the application?

A. Environment variables, set from Kubernetes Secrets for keys and passwords and from Helm values for everything else (Recommended; matches NFR15)
B. Configuration files baked into the container image
X. Other (please specify)

[Answer]: A
