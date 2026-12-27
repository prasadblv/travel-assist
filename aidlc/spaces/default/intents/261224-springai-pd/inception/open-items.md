# Open Items: Spring AI Travel Assistant

> Status of every item carried over from earlier stages. "Decided" means the design now uses the value; "Needs input" means the team or the person must supply a fact the documents cannot settle.

| # | Item | Status | Where it is used | Decision or next step |
|---|---|---|---|---|
| 1 | Hotel minimum rating: range 1 to 5 stars, default 4 | Decided (design default) | Planning request control (mockups), `minimumHotelRating` (contract summary), U5 hotel filter | Accepted as the design default. Changing it is a change request. |
| 2 | Source of the availability and reviews values (US3.4, FR4.2) | Needs input | U3 plan details (returns "none found" until confirmed); U5 only if the source is online | Name the source and the value format. Until then both fields show "none found". |
| 3 | Booking.com rate limits and cost (OQ-2) | Needs input | U5 hotel adapter, before B3 | Obtain the limits and cost from Booking.com; the hotel adapter is built after this. |
| 4 | Hosting for PostgreSQL 15 and Qdrant | Decided | Helm umbrella chart (`deploy/helm/travel-assistant/`) runs both in the cluster as subcharts | External hosting can replace them later without code changes. |
| 5 | Paths not named in the requirements (`x-design-added`): `/logout`, `/account/password`, `/admin/users`, conversation and plan lists, `/kb/documents`, `/chat/messages` | Needs confirmation | Contract summary | Confirm the paths, or give different ones. |
| 6 | Login path (FR1.2 names no path) | Decided as `/api/v1/login` | Contract summary, U1 | Change only on request. |
| 7 | Password reset | Out of scope | U1, U2 | Not in this release unless added by a change request. |
| 8 | Password rule: 12 characters, a letter and a digit (A-5) | Decided | BR1.14, S1.11, U1 and U2 | Confirm A-5 with the person if not yet confirmed. |
| 9 | Retention: daily hard delete, 30 whole days in UTC (A-4) | Decided | BR7.x in U3, PurgeOperation | Confirm A-4 if not yet confirmed. |
| 10 | Tokens: 60-minute expiry, sign-out revokes (A-6) and 401/403 rules (A-7) | Decided | BR1.2, BR1.4, BR1.7, contract summary | Confirm A-6 and A-7 if not yet confirmed. |
| 11 | Verification command for Construction checkpoints | Needs input | Each Bolt's checkpoint (B1 onward) | Choose a runnable project check once the project exists; the first checkpoint asks. |
| 12 | Walking-skeleton checkpoint approval | Required | Before B2 starts | The human approves B1 at its checkpoint. |
| 13 | Chat model provider and its key (change request 1, 2026-12-25); embedding provider and its key (change request 2, 2026-12-25) | Decided. Chat: U1 `app.llm`. Embedding: configured in U1; U4 applies it | U1 `app.llm`, `app.embedding` and the chart; U3 generation; U4 embedding and the dimension check | Chat: `none` by default; only the chosen provider's key is written. Embedding: the provider is configured. OpenAI (`text-embedding-3-small`, 1,536) is the default. The OpenAI key (`OPENAI_API_KEY`, the same variable as the openai chat provider) is required only when OpenAI is the chat or the embedding provider (change request 3, Change 1, 2026-12-25). Voyage (`voyage-4`, 1,024) is available for Claude chat and needs `VOYAGE_API_KEY` only when it is the embedding provider; no OpenAI key is needed then. Kimi offers no embeddings API (checked 2026-12-25), so there is no Kimi embedding option. Change request 3, Change 2 (2026-12-25): every embedding call names `DOCUMENT` or `QUERY`; Voyage sends `input_type`, OpenAI does not. U4 must pass `DOCUMENT` for stored chunks and `QUERY` for questions on every call. Still open for U4: whether existing collections are re-embedded when the default changes. |

## Minor review items closed in this round (U1 NFR Requirements)
- Stack corrected to the requirements: Spring Boot 4.1.x, PostgreSQL 15, OpenTelemetry Java 1.16 with OTLP.
- Purge runs once per cluster at a time (advisory lock); a second run deletes nothing new.
- Management port is kept off the Service and ingress, and a NetworkPolicy restricts it.
- Token expiry check uses the 60-second skew allowance, which is stated in both places.
- PASSWORD_RULE is in the rules (BR1.14) and the fixture passwords are checked at startup.
- NFR15 row-level security is deferred to U3; FR6.1 and FR6.2 point at the functional spec.
- Performance figures are labelled as guards set by this unit, not requirements.
