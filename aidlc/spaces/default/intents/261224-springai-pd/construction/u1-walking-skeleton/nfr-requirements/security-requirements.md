# Security Requirements: U1 Walking Skeleton

> Unit: `u1-walking-skeleton`. Built from the functional spec, `rules.md`, and NFR15.

| ID | Requirement | Rule or source |
|---|---|---|
| NFR2.1 (S1.1) | Passwords are stored only as BCrypt hashes | BR1.1, FR1.3 |
| NFR2.2 (S1.2) | Every endpoint requires a valid token except the public routes `/`, `/chat`, `/index.html`, `/app.js`, `/app.css`, `/favicon.ico` and `/api/v1/login`; the management probes are unauthenticated only on the management port and carry no user data (change request 1, R-02, R-03) | BR1.5, FR1.4 |
| NFR2.3 (S1.3) | Expired, revoked, or invalid tokens are refused with 401 TOKEN_INVALID | BR1.4, A-6 |
| NFR2.4 (S1.4) | A wrong username or password returns 401 with no hint which part is wrong | BR1.3 |
| NFR2.5 (S1.5) | The token signing key comes from the environment and is never in source | BR1.11, NFR15 |
| NFR2.6 (S1.6) | Test accounts exist only in the development profile; their passwords come from environment variables | BR1.10 |
| NFR2.7 (S1.7) | Sign-out ends the token at once and is checked on each request | BR1.7 |
| NFR2.8 (S1.8) | Transport is HTTPS at the ingress, TLS 1.2 or later, HTTP/2 enabled; cookies are not used (token in page memory) | NFR13, Q2 A, Q5 A |
| NFR2.9 (S1.9) | Input is validated at the boundary; an empty chat message is refused | BR6.2 |
| NFR2.10 (S1.10) | Conversation reads are owner-only | BR6.3, NFR15 |
| NFR2.11 (S1.11) | A password must be at least 12 characters with a letter and a digit when set; refused otherwise with PASSWORD_RULE | FR1.3, A-5 |
| NFR2.12 (S1.12) | BCrypt cost factor 12 | Security practice; change requires a decision |
| NFR2.13 (S1.13) | Brute-force risk: no lockout in this release (Q1 A); risk accepted by the person; revisit if abuse is seen | Functional Design Q1 |

Open for later units: row-level security in PostgreSQL (NFR15) is applied from U3, where the plan and conversation tables get their owner checks.
