# Security Requirements: U3 Planning

> Unit: `u3-planning` (Bolt B3). Built from `rules.md` (BR2.1, BR2.5, BR2.6) and `requirements.md` NFR13, NFR15.

| ID | Requirement | Target | Source | Status | Evidence |
|---|---|---|---|---|---|
| NFR15.1 | Token required for planning endpoints | 401 without valid token | BR2.1, FR1.4 | Met | U1 token filter wraps all non-public endpoints |
| NFR15.2 | Plan details owner-only | 403 NOT_OWNER / 404 | BR2.5 | Met | Ownership check on plan access |
| NFR15.3 | Plan lists return own plans only; no secret literals | Owner-only filtering and no secrets in source | NFR15, BR2.6 | Partly met | Owner filtering in code and DB queries; row-level security settings depend on DB role setup (not verified with a non-superuser role test); secrets from env |
| NFR13.1 | HTTPS only, TLS 1.2+, HTTP/2 at ingress | TLS 1.2 or later at ingress | NFR13 | Inherited | Ingress/TLS termination configuration (platform concern) |
