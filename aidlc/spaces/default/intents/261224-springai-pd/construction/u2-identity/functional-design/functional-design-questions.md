# Functional Design Questions: U2 Identity

These questions shape the identity unit: account creation, password change, and the Account screen. Pick one letter per question.

## Q1. Should `GET /account` return the email, or only username and role?

A. Return username and role only (the profile line needs no email) (Recommended)
B. Return username, email, and role (full profile)
X. Other (please specify)

[Answer]: A

## Q2. Does a password change end already-issued tokens?

A. No — existing tokens stay valid until they expire (Recommended; matches BR1.12)
B. Yes — all existing tokens for that user are revoked
X. Other (please specify)

[Answer]: A

## Q3. Can both Traveller and Administrator roles change their own password?

A. Yes — both roles may change their own password (Recommended; contract says "the caller's own")
B. Only Travellers may change their password
X. Other (please specify)

[Answer]: A

## Q4. Is the Account view a section inside `/chat`, or a separate route?

A. A section inside `/chat`, URL stays `/chat` (Recommended; no new public route)
B. A separate route, e.g. `/account`
X. Other (please specify)

[Answer]: A

## Q5. Is there a role selector on the Create account form?

A. Yes — Traveller or Administrator, default Traveller (Recommended; two roles exist)
B. No — always Traveller, Administrator accounts are created another way
X. Other (please specify)

[Answer]: A
