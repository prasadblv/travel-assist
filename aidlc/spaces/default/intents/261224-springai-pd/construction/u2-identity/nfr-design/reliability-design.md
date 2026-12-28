# Reliability Design: U2 Identity

> Unit: `u2-identity` (Bolt B2). Built from `nfr-requirements/reliability-requirements.md` (NFR4.6, NFR4.7). Reliability patterns that meet the requirements.

## Pattern P1 — Check everything, then write once (NFR4.6, BR1.28)
Every account write runs its refusals first and then one statement. A zero-row UPDATE becomes 401 TOKEN_INVALID, so a missing account writes nothing.

## Pattern P2 — Constraint as the last word on uniqueness (NFR4.7, BR1.21)
The pre-check gives a clear field-named refusal. The unique constraint is the backstop for concurrent creations; the constraint name decides the field.
