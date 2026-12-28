# Security Test Instructions

> Generated as an optional Build and Test instruction file (NFR security targets exist in requirements).

## Security NFR Targets Identified
| Target ID | Source | Expected Value |
|---|---|---|
| NFR15 / BR2.1 | Requirements / BR rules | Token authentication required on all non-public endpoints; 401 `TOKEN_MISSING`/`TOKEN_INVALID` without valid token |
| NFR15.2 / BR2.5 | Requirements / BR rules | Owner-only access to plans, conversations, documents; 403 `NOT_OWNER` for other users' resources |
| NFR15.3 | NFR security requirements | Row-level security / owner-scoped queries; secrets never logged; password hashing BCrypt cost 12 |
| NFR13.1 / HTTPS + CR5 toggle | Requirements | TLS 1.2+ at ingress in production (infrastructure concern); application HTTP/HTTPS toggle `server.ssl.enabled` with HTTP enabled by default (`false`) and HTTPS opt-in via `SERVER_SSL_ENABLED=true` using `server.ssl` key-store certificate settings |
| BR1.5 | U1 rules | Public routes limited to `/`, `/chat`, `/index.html`, `/app.js`, `/app.css`, `/favicon.ico`, `/api/v1/login`; management probes only on management port 8081 |
| BR1.20 | U2 rules | Administrator-only account creation and knowledge management endpoints return 403 `ROLE_REQUIRED` for Travellers |
| BR1.14 | U1 rules | Password rule enforced (≥11 chars, letter, digit) |
| Secrets handling | CR1.2, CR3.1, NFR15 | API keys, JWT secret, DB password read from environment; never logged; redacted in `toString` |

## Automated Security Checks Executable in Build and Test
These run via Maven and are part of `./mvnw -B verify` (unit and integration tests):
- **Authentication tests**: 401 without token, invalid token rejected, revoked token rejected
- **Authorization tests**: owner-only access enforced, 403 for wrong owner, 403 for non-admin on admin endpoints
- **Input validation tests**: password rule, empty message, BOM-only/invalid files rejected with 400 `VALIDATION_FAILED`
- **Error model tests**: RFC 9457 Problem Details with stable codes, no sensitive data leaked
- **Secrets redaction tests**: LLM/embedding `toString` redacts keys; logs do not contain prompt text, user text, or keys
- **HTTP/HTTPS toggle tests** (`TlsToggleConfigurationTest`, CR5): HTTP serves by default with `server.ssl.enabled=false`; `SERVER_SSL_ENABLED=true` starts Tomcat over HTTPS serving a `keytool`-generated PKCS12 certificate (verified via TLS handshake); enabling SSL with an unreadable keystore fails startup fast. Keystore passwords come from environment/Secret only, never logged.

## Commands
```bash
# Security-focused unit tests (part of full verify)
./mvnw -B test -Dtest='com.travelassistant.identity.TokenServiceTest,com.travelassistant.identity.TokenAuthenticationFilterTest,com.travelassistant.identity.AuthControllerTest,com.travelassistant.identity.AdminUserControllerTest,com.travelassistant.identity.AccountControllerTest'

# Full suite including security integration tests
./mvnw -B verify
```

## Static Application Security Testing (SAST) / Dependency Scan
- Not configured as a separate Maven plugin in this project's `pom.xml` (Spotless and Checkstyle are code-style tools, not security scanners).
- Optional future enhancement: OWASP Dependency-Check Maven plugin or GitHub Dependabot for CVE scanning of third-party dependencies.
- Helm `networkpolicy.yaml` provides network-level isolation for Qdrant; CNI behavior verified in staging.

## Not Verified Locally
- Live TLS termination / HTTPS enforcement (ingress/platform concern)
- Dynamic application security testing (DAST) against running app (requires deployed environment)
- Kubernetes NetworkPolicy enforcement on target CNI (R-08 open item)
