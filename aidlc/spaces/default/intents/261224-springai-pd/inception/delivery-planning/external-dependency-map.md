# External Dependency Map: Spring AI Travel Assistant

> Stage: Delivery Planning. Each outside dependency, the Bolt that uses it, and the point by which it must be settled (Q5 A: before the Bolt that uses it starts).

| Dependency | Kind | Used by Bolt | Owner | Needed for | Must be settled before | Status |
|---|---|---|---|---|---|---|
| OpenAI chat model (API key) | API | B1 (chat), B5 (plans) | Human (account and key) | FR2.1, FR2.2 | B1 starts | Key needed |
| OpenAI embeddings `text-embedding-3-small` (API key) | API | B4 | Human (account and key) | FR3.2 | B4 starts | Key needed |
| Qdrant (vector store, `knowledge_custom`) | Service | B4 | Human (hosting) | FR3.2, NFR2, NFR6 | B4 starts | Hosting to choose (Build) |
| PostgreSQL | Service | B1 (users, tokens), B2, B5 (plans) | Human (hosting) | FR1.3, FR7.1 | B1 starts | Hosting to choose (Build) |
| OpenWeatherMap (API key) | API | B3 | Human (account and key) | FR5.1 | B3 starts | Key needed |
| Booking.com (API key) | API | B3 | Human (account and key) | FR5.2 | B3's hotel adapter starts | Key needed; rate limits and cost open (OQ-2) |
| Google Places (API key) | API | B3 | Human (account and key) | FR5.3 | B3 starts | Key needed |
| Availability and reviews source | Unknown | B5 | Human (decision) | FR4.2, US3.4 | B5 starts; until then "none found" | Open (not named in requirements) |
| Helm chart and Kubernetes cluster | Deployment | Operation phase (not a Bolt) | Human | Deployment spec | Deployment Execution | Chart written; cluster not provisioned |

## Notes

- Keys are kept out of source code (NFR15); they come from environment variables or a secrets store, set up in Build.
- If a key or source is not ready when its Bolt starts, the Bolt builds against a test double and the real source is connected before the Bolt's checkpoint.
- OQ-2 (Booking.com rate limits and cost) must be answered before the hotel adapter is built in B3.
