# Requirements: Spring AI Travel Assistant

> Source: `springai-travel-assistant-spec.md` (v1.0.0), with answers from the requirements questions (all A).
> Stage: Requirements Analysis

## Intent analysis

A travel-planning service for signed-in users. A user describes a trip in plain language and gets a structured plan that combines the team's own travel knowledge with live weather, hotel, and attraction data. Administrators maintain the knowledge base. The goal is a single conversational entry point for planning a trip.

## Functional requirements

### FR1. Accounts and authentication
- FR1.1. An administrator creates user accounts. Users cannot self-register.
- FR1.2. Users log in with username and password. A successful login returns a signed JWT.
- FR1.3. Passwords are stored as BCrypt hashes and must pass a password-strength check when an account is created or its password is set.
- FR1.4. Every endpoint except login requires a valid JWT.

### FR2. Travel agent
- FR2.1. A user request (destination, dates, constraints) produces a structured travel plan.
- FR2.2. Planning runs in order: intent classification, knowledge retrieval, LLM generation, any needed tool calls, then the plan is returned.
- FR2.3. Each user's conversation history is kept for 30 days and used as context for that user's requests (FR7.1).
- FR2.4. Generated plans are saved to the database under the requesting user.

### FR3. Knowledge base
- FR3.1. Administrators load documents with metadata through `POST /api/v1/kb/load`.
- FR3.2. Each document is embedded with OpenAI `text-embedding-3-small` (1,536 dimensions) and stored in the Qdrant collection `knowledge_custom`.
- FR3.3. Administrators run retrieval tests through `POST /api/v1/kb/retrieve`, which returns the top-k matches with similarity scores.
- FR3.4. Administrators can update and delete stored knowledge documents.

### FR4. Travel details API
- FR4.1. `GET /api/v1/travel/plans/{id}` returns a plan only to the user who owns it.
- FR4.2. `GET /api/v1/travel/details` returns plan details, including availability and reviews.
- FR4.3. `GET /api/v1/travel/search` searches only the caller's own plans by destination or constraint.
- FR4.4. `GET /api/v1/travel/available` returns available travel dates.
- FR4.5. `GET /api/v1/travel/status` returns the status of a plan.

### FR5. Online information tools
- FR5.1. Weather: current and forecast weather from OpenWeatherMap.
- FR5.2. Hotels: search by city and rating through Booking.com.
- FR5.3. Attractions: nearby attractions from Google Places.
- FR5.4. If a tool fails, the plan is still returned, with that section marked as unavailable.

### FR6. Chat UI
- FR6.1. A login page takes a username and password.
- FR6.2. A query page lets the user chat with the agent and shows the travel plan.
- FR6.3. The knowledge-base upload screen is visible to administrators only.
- FR6.4. The UI is in English only.

### FR7. Data retention
- FR7.1. Travel plans and conversation history are deleted 30 days after they are created.

## Non-functional requirements

- NFR1. Plan generation: P95 under 2 seconds.
- NFR2. Vector search: P95 under 200 ms.
- NFR3. Embedding success rate: at least 99.5%.
- NFR4. Online tool availability: at least 99.5%.
- NFR5. Knowledge load API: P95 under 500 ms.
- NFR6. Knowledge retrieval from Qdrant: P95 under 150 ms.
- NFR7. Travel details API: P95 under 800 ms.
- NFR8. Concurrency: 1,000 concurrent users.
- NFR9. Throughput: 1,000 requests per second sustained. 10,000 requests per second is a stretch goal.
- NFR10. Error rate under load: below 0.5%.
- NFR11. Memory per knowledge-API request: below 50 MB.
- NFR12. Trace coverage: 100% of requests produce traces.
- NFR13. Transport: HTTPS only, TLS 1.2 or later, HTTP/2 enabled.
- NFR14. Metrics: `travel-agent.request.duration`, `travel-agent.rag.search.duration`, `travel-agent.embedding.error`, `travel-agent.tool.called`, and `travel-agent.vector.search.ratio` are exported.
- NFR15. Security: no secrets in source code; users can read only their own plans (enforced in the database by row-level security).

## Constraints

- Technical: Java 21, Spring Boot 4.1.x, PostgreSQL 15, Qdrant 1.15.x, OpenTelemetry Java 1.16.
- Business: booking and payment are out of scope. The assistant suggests hotels but does not reserve them.
- Organisational: practices as affirmed in `team-practices.md` (pull requests into `main`, walking skeleton first, test-after, staging deploy on merge, manual production approval, standard Java formatter and linter in CI).

## Assumptions

- A-1. Java artifacts and Spring starters are taken from their published Maven coordinates. The spec's `com.taikoao`, `io.k8s`, and `com.qdrant` coordinates are not used, because they are not standard published artifacts. Reason: they could not be verified.
- A-2. The knowledge base stores vectors of 1,536 dimensions. If the embedding provider changes, the collection must be rebuilt. Reason: Q1 answer A.
- A-3. Hotel and weather data are fetched live for each request. Reason: the spec names live providers and does not mention caching.

## Out of scope

- Booking, reservation, or payment of hotels, flights, or attractions.
- Mobile applications; the web chat UI is the only client.
- Self-registration of users (Q3 answer A).
- Languages other than English (Q6 answer A).
- Multi-tenant isolation beyond per-user plans and role checks.

## Open questions

- OQ-1. Deletion after 30 days (FR7.1): is it a hard delete or a soft delete kept for audit? Resolve in Units Generation or Functional Design.
- OQ-2. Hotel rate limits and cost for Booking.com: resolve before the hotel tool is built.

## Change requests

### 2026-12-25: Chat model provider and public routes (change request 1, U1 Bolt B1)
- CR1.1. Public routes: the sign-in and chat pages, their static assets (`/`, `/chat`, `/index.html`, `/app.js`, `/app.css`, `/favicon.ico`) and `POST /api/v1/login` need no token. The management probes need no token on the management port only. This refines FR1.4 ("every endpoint except login"); it adds no new endpoint.
- CR1.2. The chat model provider is chosen by configuration: `none` (default; no model is called), `anthropic` (Claude), `openai`, or `kimi`. Each provider's key comes from an environment variable and is never logged. An unknown provider stops startup.
- CR1.3. A failed model call returns one of three stable codes: `LLM_TIMEOUT`, `LLM_UNAVAILABLE`, `LLM_REJECTED`.
- CR1.4. OpenAI remains the embedding provider (`text-embedding-3-small`, 1,536 dimensions). FR3.2 and A-2 are unchanged.
- Affected units: **U3 (u3-planning)**, which calls the chosen provider for LLM generation (FR2.2), and **U4 (u4-knowledge)**, which still embeds with OpenAI and therefore needs an OpenAI key whatever provider is chosen for generation. U4 must read its own embedding key (see the open item in `inception/open-items.md`, row 13).
- Source of the change: review findings R-02 and R-03 on U1 code generation, and the person's request for a multi-provider LLM layer.

### 2026-12-25: Embedding provider layer and 80% build threshold (change request 2, U1 Bolt B1)
- CR2.1. The embedding provider is chosen by configuration: `openai` (default; `text-embedding-3-small`, 1,536 dimensions, the required model) or `voyage` (Voyage AI `voyage-4`, 1,024 dimensions). Embeddings are no longer tied to OpenAI. Anthropic offers no embeddings API and its guide points to Voyage AI, so Voyage is the option for users of Claude chat. Kimi (Moonshot) publishes no embeddings endpoint, so it is not an embedding option. This supersedes CR1.4 for the choice of provider; the required model and dimension in FR3.2 and A-2 are unchanged.
- CR2.2. Switching the embedding provider or model changes the vector space. A collection built with one provider or model is rebuilt before another is used. The collection name carries the provider, the model and the dimension, and a stored collection of another dimension refuses start.
- CR2.3. The build enforces a line-coverage threshold of 80%, measured on the combined unit and integration data: for the whole bundle and for the `identity` and `chat` packages. `./mvnw verify` fails below it. No package is excluded to pass the threshold.
- Affected units: **U4 (u4-knowledge)** for CR2.1 and CR2.2, since U4 calls the embedding client, checks the stored collection's dimension at startup, and needs the embedding key of the chosen provider (open item 13, updated). The **whole build** for CR2.3, since the threshold applies to the build of every unit's code.
- Source of the change: the person's request (2026-12-25) for an embedding provider layer that is not tied to OpenAI, and for an 80% coverage threshold in the build.

### 2026-12-25: Key rule and retrieval input type for embeddings (change request 3, U1 Bolt B1)
- CR3.1. The OpenAI key is required only when OpenAI is the chat provider or the embedding provider. With the embedding provider `voyage`, no OpenAI key is needed, and `VOYAGE_API_KEY` is required instead. The chat rule (CR1.2) and the embedding rule each add their own requirement and never a second one for the same key. This supersedes the earlier statement that `OPENAI_API_KEY` is required in every environment, including when chat is `none` (change request 2 decision, `code-generation-plan.md`). The rule applies in the application's startup, the Helm chart's Secret, and the CI key checks.
- CR3.2. Every embedding call names its input type, `DOCUMENT` (texts stored for retrieval) or `QUERY` (texts a user searches with). Voyage receives it as `input_type`; OpenAI has no such field and does not receive it. The input type is part of the retrieval contract.
- Affected units: **U4 (u4-knowledge)** must pass `DOCUMENT` on every call that stores a chunk and `QUERY` on every call that embeds a question, and must not use one type for both. U4 also needs only the key of its chosen embedding provider, under the rule in CR3.1.
- Source of the change: review of change request 2 on the person's request, to make the key requirement follow the chosen provider and to record the retrieval input type for U4.

### 2026-12-28: Loop-back 1 repair (change request 4, all Bolts)
- CR4.1. Planning package line coverage was 9.81% (26/265 lines) vs the 80% target stated in `u3-planning/code-generation/unit-test-instructions.md`. Root cause: `ChatService` not invoking `TripValidator`/`SectionGatherer`/`PlanNarrator`, C3 endpoints unimplemented, `pom.xml` JaCoCo PACKAGE rule missing for `com.travelassistant.planning`. Fix: wired `ChatService` contract-shaped `{ conversationId, message }` travel requests through `TripValidator` → `SectionGatherer` → `PlanNarrator` → `PlanService`; implemented `PlanController` and `ConversationController` C3 endpoints with owner checks; registered `PlanningPurgeOperation`; added unit and integration tests; added `com.travelassistant.planning` to `pom.xml` JaCoCo PACKAGE gate at 0.80. Result: planning coverage 98.37% (723/735 lines).
- CR4.2. Cross-unit traceability sensor returned `pass: false` with 24 uncovered IDs. Root cause: U1 `traceability.json` `coverage` shape not an array; U2 `traceability.json` `target` values referencing method names/prose instead of file paths; U3 `traceability.json` missing real file targets. Fix: updated U1 and U2 `traceability.json` records in place (array-shaped `coverage` with `{id, status, target}` using existing file paths for OK rows, explicit justifications for N/A rows); refreshed U3 `traceability.json` by code-generation loop-back with 86 real file targets. Result: cross-unit `sensor-traceability --stage build-and-test` returns `pass: true`, `uncovered: []`.
- CR4.3. `deleteRevision` added to `KnowledgeVectorStore` for revision-scoped cleanup (never deletes concurrent winner's vectors). Ensures vector cleanup is scoped to the requesting revision, preserving the concurrent winner's vectors.
- CR4.4. Construction checkpoint for `u3-planning` was re-verified and re-approved after loop-back 1 repair, with all 5 construction stages (functional-design, nfr-requirements, nfr-design, infrastructure-design, code-generation) passing `./mvnw -B verify` with 80% JaCoCo gate, Spotless/Checkstyle clean.
- Source of the change: Loop-back 1 resolution on 2026-12-28 after Build and Test failure predicate: (1) T6 planning coverage 9.81% vs 80% target, (2) TR-1 cross-unit traceability `pass: false` with 24 uncovered IDs.

### 2026-12-28: TLS certificate configuration and HTTP/HTTPS toggle (change request 5)
- CR5.1. TLS certificate configuration is declared under `server.ssl` in `application.yml` (and mirrored in `application-prod.yml` for the prod profile): `key-store-type` (`PKCS12` default), `key-store`, `key-store-password`, `key-alias`, and `client-auth` (`none` default; `want` or `need` for mutual TLS). Optional mutual-TLS `trust-store` settings are documented as commented examples because Spring Boot builds a trust store whenever `trust-store-type` is set. All values come from environment variables (`SERVER_SSL_KEY_STORE`, `SERVER_SSL_KEY_STORE_PASSWORD`, `SERVER_SSL_KEY_STORE_TYPE`, `SERVER_SSL_KEY_ALIAS`, `SERVER_SSL_CLIENT_AUTH`), never hardcoded secrets.
- CR5.2. A toggle switch controls HTTP vs HTTPS on the application connector: `server.ssl.enabled`, bound to `${SERVER_SSL_ENABLED:false}`. **HTTP is enabled by default** (`server.ssl.enabled=false`); setting `SERVER_SSL_ENABLED=true` (or `--server.ssl.enabled=true`) switches the connector to HTTPS using the configured key store. When enabled without a readable key store, startup fails fast.
- CR5.3. This refines NFR13 ("HTTPS only, TLS 1.2 or later, HTTP/2 enabled") and PRD NFR-13: the application now supports both HTTP (default) and HTTPS. `server.http2.enabled` remains `true`, which applies to HTTPS connections (Tomcat serves HTTP/1.1 on plain HTTP). For production HTTPS on the public host, TLS 1.2+ and HTTP/2 continue to terminate at the ingress (cert-manager, `values.yaml` `tls.*`); pod-to-ingress traffic uses HTTP by default unless `app.ssl.enabled` is enabled. Helm chart support: `app.ssl.enabled` (default `false`), `app.ssl.keyStore`/`keyStoreType`/`keyAlias` in the ConfigMap, `secrets.sslKeyStorePassword` in the Secret (`SERVER_SSL_KEY_STORE_PASSWORD`), and `nginx.ingress.kubernetes.io/backend-protocol: "HTTPS"` on the Ingress when `app.ssl.enabled` is true.
- Source of the change: the person's request (2026-12-28) to add TLS certificate information to `application.yml` (the project file is `application.yml`), update the documents, and provide an HTTP/HTTPS toggle with HTTP enabled by default.
