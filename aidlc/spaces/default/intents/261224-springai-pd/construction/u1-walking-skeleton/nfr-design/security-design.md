# Security Design: U1 Walking Skeleton

> Unit: `u1-walking-skeleton`. Built from `nfr-requirements/security-requirements.md` (S1.1 to S1.13).

| Control | Design | Requirement |
|---|---|---|
| Authentication filter | A Spring Security filter reads the Bearer token on every request except the public routes (`/`, `/chat`, `/index.html`, `/app.js`, `/app.css`, `/favicon.ico`, `/api/v1/login`) and the management probes on the management port; it validates the token and builds the Caller | S1.2, S1.3, BR1.4, BR1.5 |
| Probe access | A separate highest-precedence chain permits `/actuator/health/liveness` and `/actuator/health/readiness` only when the request arrives on the management port; the same paths on the application port need a token (change request 1, R-03) | S1.2, BR1.5 |
| Token signing | Signing key from an environment secret (Kubernetes Secret); changing it ends all tokens | S1.5, BR1.11 |
| Revocation | `token_revocation` checked per request (Q2 A); sign-out inserts the token id | S1.7, BR1.7 |
| Passwords | BCrypt, cost factor 12; the password rule is a shared validator used by fixtures and, later, U2 | S1.1, S1.11, S1.12, BR1.14 |
| Error responses | Problem Details with stable codes; wrong credentials never say which part failed | S1.4 |
| Fixture accounts | Development profile only; passwords from environment variables and checked at startup | S1.6, BR1.10 |
| Transport | HTTPS at the ingress; TLS 1.2 or later, HTTP/2. Inside the cluster the application connector uses HTTP by default with an HTTP/HTTPS toggle (`server.ssl.enabled` = `${SERVER_SSL_ENABLED:false}` in `application.yml`, CR5); setting `SERVER_SSL_ENABLED=true` enables HTTPS on Tomcat with `server.ssl` key-store certificate settings (`key-store`, `key-store-password` from env/Secret, `key-store-type`, `key-alias`) and HTTP/2 on TLS | S1.8 |
| Input checks | Message and password inputs validated at the boundary | S1.9 |
| Brute force | No lockout (Q1 of Functional Design, A); risk accepted and recorded | S1.13 |
| Secrets in logs | Logs never carry tokens, passwords, or message text (Q4 A) | O1.2 |
| Model provider keys | The key of the chosen provider comes from an environment variable only; the log carries provider, model, outcome and duration, never the key, prompt or reply (change request 1, BR1.15, BR1.16) | S1.5, O1.2 |
| Embedding provider keys | `OPENAI_API_KEY` and `VOYAGE_API_KEY` come from environment variables only, as the chat keys do; the key is redacted in settings output; the embedding log carries provider, model, count, outcome and duration, never the key or the text (change request 2, BR1.17, BR1.18). Key rule (change request 3, Change 1): only the chosen embedding provider's key is required, so a Voyage deployment needs no OpenAI key; a key that is not needed is not written to the Secret | S1.5, O1.2 |
| Retrieval input type | Every embedding call names `DOCUMENT` or `QUERY`; the type is logged at most, never the text (change request 3, Change 2, BR1.18). It does not carry data that needs protection, so it adds no control of its own | S1.5, O1.2 |

Threats the design addresses: token theft (short expiry, revocation), password database theft (BCrypt), and key leakage (environment only).

Page memory is readable by any script, so page memory is not a defence against cross-site scripting. Mitigations for the skeleton: the page renders text only (no HTML from messages), the content security policy forbids inline scripts, and the chat reply is escaped on output. Tokens stay in page memory (Q2 A) and the XSS controls are the defence.

Clock skew: the 60-second allowance in BR1.11 applies to the expiry check in BR1.4 on every replica.
