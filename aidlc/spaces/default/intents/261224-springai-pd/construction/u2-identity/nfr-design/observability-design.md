# Observability Design: U2 Identity

> Unit: `u2-identity` (Bolt B2). Built from `nfr-requirements/observability-requirements.md` (NFR12, NFR14). Observability patterns that meet the requirements.

U2 inherits U1's observability: the request filter wraps every request (NFR12, 100% trace coverage), and metrics are keyed by route template (NFR14, `travel-agent.request.duration` per route including `/api/v1/account` and `/api/v1/admin/users`).
