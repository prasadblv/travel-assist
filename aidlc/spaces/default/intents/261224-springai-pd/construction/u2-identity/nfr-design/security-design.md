# Security Design: U2 Identity

> Unit: `u2-identity` (Bolt B2). Built from `nfr-requirements/security-requirements.md` (NFR2.14 to NFR2.18, NFR15) and `functional-spec` (BR1.20–BR1.32). Security patterns that meet the requirements.

## Pattern P4 — Secrets stay out of every output (NFR2.14, BR1.30)
Responses are built from `AccountProfile`, which has no password field. Log lines record `account created: role=...` and `password changed: role=...` only. No username, email, password, or hash appears in a log line. The page renders account data with `textContent` only.

## Pattern P3 — Two layers of role control (NFR2.16, BR1.20, BR1.32)
Layer 1, the token filter (U1): every request other than public routes needs a valid token; an unsigned request gets 401 TOKEN_MISSING. Layer 2, the role check: `AdministratorCheck.requireAdministrator` runs inside the administrator endpoint.
