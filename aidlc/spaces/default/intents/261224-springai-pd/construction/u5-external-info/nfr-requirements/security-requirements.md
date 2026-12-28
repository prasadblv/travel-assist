# Security Requirements: U5 External Information

> Unit: `u5-external-info` (Bolt B5). Built from `functional-spec` (BR5.1–BR5.7) and `rules` (BR5.1–BR5.7). U5 calls third-party APIs (OpenWeatherMap, Booking.com, Google Places) through contract C8. No user data leaves the application except destination, dates, and query text sent to online sources.

| ID | Requirement | Target | Source | Status | Evidence |
|---|---|---|---|---|---|
| BR5.1–BR5.7 | Third-party API calls carry no secrets; keys are environment variables | API keys never in source or logs | NFR15, BR5.1–BR5.7 | Met | C8 interface: adapters receive keys from environment; no key logged (O1.2) |
| NFR15 | No secrets in source; secrets from the environment | no literal secret in U5 code | NFR15 | Met | U5 adds no secret; provider keys come from `OPENAI_API_KEY`, etc. via Helm/CI |
| NFR13 | HTTPS at the ingress; TLS 1.2 or later | ingress policy | NFR13 | Inherited | U1's ingress enforces HTTPS/TLS 1.2+; U5 calls third-party HTTPS endpoints |
