# Product Requirements Document: Spring AI Travel Assistant

> Document: `aidlc/prd/springai-travel-assistant-prd.md`
> Source: `springai-travel-assistant-spec.md` (v1.0.0, Draft)
> Version: 1.1.0
> Status: Draft for review

---

## 1. Summary

The Spring AI Travel Assistant is a Spring Boot service that helps a signed-in user plan trips. It answers travel questions in a chat UI, generates itineraries from a retrieval-augmented knowledge base, and calls online tools for weather, hotels, and attractions. Administrators load custom knowledge into a vector index. The service is deployed on Kubernetes with a Helm chart that runs the application, PostgreSQL, and Qdrant in one release, with TLS issued by cert-manager.

## 2. Problem and Goals

Travellers spend hours comparing sources for a trip. The assistant gives one conversational entry point that combines the team's own travel knowledge with live information.

Goals:
- G1. Generate a travel plan from a natural-language request in under 2 seconds at P95.
- G2. Ground answers in curated knowledge loaded by administrators.
- G3. Keep every request traceable through OpenTelemetry.
- G4. Deploy to Kubernetes from a single Helm release with HTTPS only.

Non-goals (this version):
- Booking or payment. The assistant suggests hotels; it does not reserve them.
- Multi-tenant isolation beyond per-user plans and role checks.
- Mobile apps. The web chat UI is the only client.

## 3. Users and Roles

| Role | Who | Can do |
|------|-----|--------|
| `travel_agent` (user) | Traveller | Log in, chat, view and save own plans |
| `admin` | Knowledge curator | Everything a user can do, plus load and test the knowledge base |
| `readonly` (database) | Analytics | Read-only database access; not an application role |

The spec used `travel_agent` as both a user role and a database role. This PRD keeps them separate: `travel_agent` is the application's **user** role, and `travel_agent` is also the PostgreSQL **application database user**. Both names are kept because the spec uses them, and the two meanings never mix in code.

## 4. Functional Requirements

### 4.1 Authentication and users
- FR-AUTH-1. Users log in with username and password; the service returns a signed JWT.
- FR-AUTH-2. Passwords are stored as BCrypt hashes. Password strength is validated at registration.
- FR-AUTH-3. Every API call except login requires a valid JWT.
- FR-AUTH-4. Users are stored in PostgreSQL with: `id`, `username`, `password_hash`, `email`, `role`, `created_at`, `last_login`.

### 4.2 Travel agent
- FR-AGENT-1. A user request (destination, dates, constraints) produces a structured travel plan.
- FR-AGENT-2. The agent runs intent classification, then RAG retrieval, then LLM generation, then any needed tool calls, then returns the plan.
- FR-AGENT-3. Conversation context is kept per session within the model's context window.
- FR-AGENT-4. Generated plans are saved to PostgreSQL under the requesting user.
- FR-AGENT-5. The chat model is chosen by configuration: `none` (default), `anthropic` (Claude), `openai`, or `kimi`. Startup stops on an unknown or incompletely configured provider. Model failures return `LLM_TIMEOUT`, `LLM_UNAVAILABLE` or `LLM_REJECTED` (change request 1, 2026-12-25).

### 4.3 Knowledge base (RAG)
- FR-KB-1. `POST /api/v1/kb/load` accepts documents and metadata. Admin role required.
- FR-KB-2. Each document is embedded and stored in the Qdrant collection `knowledge_custom`.
- FR-KB-3. `POST /api/v1/kb/retrieve` returns the top-k matches with similarity scores. Admin role required.
- FR-KB-4. The embedding provider is chosen by configuration: OpenAI `text-embedding-3-small` (1,536 dimensions, the default) or Voyage AI `voyage-4` (1,024 dimensions, for users of Claude chat, since Anthropic offers no embeddings API). Kimi offers no embeddings API. A local model is the fallback. Switching the provider or model requires a rebuilt collection (change request 2, 2026-12-25). Only the chosen embedding provider's key is required: `OPENAI_API_KEY` when OpenAI is the embedding provider (or the chat provider is openai), `VOYAGE_API_KEY` when Voyage is chosen (change request 3, Change 1, 2026-12-25). Every embedding call names its input type, `document` for stored chunks or `query` for questions; Voyage receives it as `input_type`, and OpenAI has no such field (change request 3, Change 2).

### 4.4 Travel details API
- FR-API-1. `GET /api/v1/travel/plans/{id}`: fetch a plan the caller owns.
- FR-API-2. `GET /api/v1/travel/details`: plan details including availability and reviews.
- FR-API-3. `GET /api/v1/travel/search`: search plans by destination or constraint.
- FR-API-4. `GET /api/v1/travel/available`: available travel dates.
- FR-API-5. `GET /api/v1/travel/status`: plan status.

### 4.5 Online information tools
- FR-TOOL-1. Weather (OpenWeatherMap): current and forecast.
- FR-TOOL-2. Hotels (Booking.com or Expedia): search by city and rating.
- FR-TOOL-3. Attractions (Google Places): nearby attractions.
- FR-TOOL-4. A tool failure must not fail the whole request; the plan notes the missing section.

### 4.6 Chat UI
- FR-UI-1. Login page with username and password. Successful login stores the JWT for the session.
- FR-UI-2. Query page: chat with the agent and show the travel plan.
- FR-UI-3. The RAG upload screen is visible to admins only.

## 5. Non-Functional Requirements

| ID | Requirement | Target | Measured by |
|----|-------------|--------|-------------|
| NFR-1 | Plan generation response time | P95 < 2 s | k6 + OTel traces |
| NFR-2 | Vector search latency | P95 < 200 ms | OTel metric `travel-agent.vector.search.ratio` and span duration |
| NFR-3 | Embedding success rate | ≥ 99.5% | `travel-agent.embedding.error` |
| NFR-4 | Online tool availability | ≥ 99.5% | `travel-agent.tool.called` error rate |
| NFR-5 | RAG load API P95 | < 500 ms | k6 |
| NFR-6 | RAG retrieve (Qdrant) P95 | < 150 ms | k6 |
| NFR-7 | Travel API P95 | < 800 ms | k6 |
| NFR-8 | Concurrency | 1,000 concurrent users | k6 |
| NFR-9 | Throughput | 1,000 requests/s sustained, 10,000 requests/s is a stretch goal | k6 |
| NFR-10 | Error rate under load | < 0.5% | k6 |
| NFR-11 | RAG request memory | < 50 MB per request | JVM heap profile under k6 |
| NFR-12 | Trace coverage | 100% of requests | OTel trace count vs request count |
| NFR-13 | Transport | Ingress HTTPS with TLS 1.2+, HTTP/2 enabled when `tls.enabled=true`; application connector supports HTTP (default) or HTTPS via `server.ssl.enabled` toggle (change request 5) | `TlsToggleConfigurationTest`, `helm template`, ingress config test |

Corrections to the spec:
- The spec sets throughput at 10K req/s while concurrency is 1,000+. A single-replica deployment cannot meet 10K req/s with an LLM call per request. This PRD makes 1,000 req/s the committed target and 10K a stretch goal.
- "RAG retrieval top-k 1.0" is not a target. Top-k is a configuration value (default 5), so it is removed from the NFRs.

## 6. Architecture

- **Application:** Spring Boot 4.1.x on Java 21, `spring-boot-starter-web` with HTTP/2, Spring Data JPA, validation, actuator, Spring Security with JWT, Spring AI for the agent and vector store.
- **Database:** PostgreSQL 15, Flyway migrations, HikariCP. Row-level security is enforced on the `travel_plans` table by `user_id`.
- **Vector store:** Qdrant 1.15.x, collection `knowledge_custom`, 1,536 dimensions with OpenAI `text-embedding-3-small`, or 1,024 with Voyage `voyage-4` (change request 2; the collection name carries provider, model and dimension), HNSW index, upsert batch size 1,000.
- **Observability:** OpenTelemetry Java agent, OTLP export to a collector; Jaeger reads traces from the collector.
- **Model providers:** one chat model chosen by `app.llm.provider` (Claude, OpenAI, or Kimi through the Chat Completions format). The embedding provider is chosen by `app.embedding.provider` (OpenAI `text-embedding-3-small` by default, or Voyage AI `voyage-4`). The collection name carries provider, model and dimension (change request 2).
- **Transport:** TLS is terminated at the Kubernetes ingress controller using a certificate from cert-manager (Let's Encrypt) when `tls.enabled` is true. The application connector supports HTTP (default) or HTTPS through `server.ssl.enabled` (`SERVER_SSL_ENABLED`, default `false`, change request 5). Certificate and key-store settings live under `server.ssl` in `application.yml` (`key-store`, `key-store-password` from `SERVER_SSL_KEY_STORE_PASSWORD`, `key-store-type`, `key-alias`, `client-auth`); the keystore password is carried by a Secret, never a ConfigMap. Traffic inside the cluster uses ClusterIP services.

Corrections to the spec:
- The spec gave Qdrant 384 dimensions. `text-embedding-3-small` produces 1,536 by default, so the collection is set to 1,536. If a local fallback model is used, its dimension must match the collection.
- The spec named Jaeger as both the trace UI and a Prometheus scrape target. This PRD sends traces to Jaeger through the OTel collector and sends metrics to Prometheus through `/actuator/prometheus`.
- The spec named `com.taikoao:*`, `io.k8s:*`, `com.qdrant:spring-boot-starter-qdrant`, and `spring-boot-starter-jwt`. None of these are standard published artifacts. The build must use verified Maven coordinates (Spring Boot starters, `io.jsonwebtoken:jjwt`, the Spring AI Qdrant vector store starter, and `io.opentelemetry.instrumentation`). Each coordinate must be confirmed at build time.
- The spec's Docker Compose and Kubernetes snippets set `SPRING_KETASPIENT_SERVICE`. This is not a Spring property and is removed. The Qdrant host is set with `SPRING_AI_VECTORSTORE_QDRANT_HOST`.
- The spec's datasource host `pg-pod` is a Kubernetes pod name that does not resolve. The Helm chart uses the PostgreSQL service name instead.

## 7. Data Model

`users`: `id` (PK), `username` (unique), `password_hash`, `email` (unique), `role` (`user` | `admin`), `created_at`, `last_login`.

`travel_plans`: `id` (PK), `user_id` (FK users), `destination`, `plan_json` (JSONB), `status`, `created_at`, `updated_at`. Indexes on `user_id`, `status`, and a GIN index on `plan_json` for full-text search. The spec's "FULLTEXT" index is not a PostgreSQL index type; a GIN index on a `tsvector` column is used instead.

Corrections to the spec:
- The spec's `users` column list had `created_at` twice and included `travel_plan` and `last_updated_at` on the same table. Plans are stored in `travel_plans`; users keep their own columns only.
- "Rows per day (max) 1,000,000" is a capacity note, not a schema item, so it is moved to section 9.

## 8. Security

- Public ingress traffic uses HTTPS when `tls.enabled` is true (change request 5 refines the earlier HTTPS-only rule: the application connector itself defaults to HTTP via `server.ssl.enabled=false` and can be switched to HTTPS by setting `SERVER_SSL_ENABLED=true` with the `server.ssl.*` certificate configuration in `application.yml`).
- JWT signing secret comes from a Kubernetes Secret, never from source or values files.
- Public routes without a token: the sign-in and chat pages, their static assets, and `POST /api/v1/login`. Management probes are unauthenticated only on the management port (change request 1).
- Model provider keys come from environment variables only; logs carry provider, model, outcome and duration, never the key, prompt or reply.
- Embedding provider keys (`OPENAI_API_KEY`, `VOYAGE_API_KEY`) follow the same rule (change request 2). Only the chosen provider's key is required; the OpenAI key is required only when OpenAI is the chat or the embedding provider, and the Voyage key only when Voyage is the embedding provider (change request 3, Change 1).
- Admin endpoints require the `admin` role.
- Pods run as non-root with a read-only root filesystem and all capabilities dropped.
- Row-level security on `travel_plans` uses `current_setting('app.user_id')` set per connection.
- No production secrets in source. The Helm chart reads secrets from a Secret object.

## 9. Capacity

- Expected writes: up to 1,000,000 plan or chat records per day. Sized as 1,000,000 × ~2 KB ≈ 2 GB per day before indexes; PostgreSQL storage is sized for 30 days of retention in the chart default (10 Gi, to be raised per environment).

## 10. Deployment

One Helm release, `deploy/helm/travel-assistant/`, deploys:

| Component | Kind | Default |
|-----------|------|---------|
| Application | Deployment (2 replicas), Service, optional HPA, PodDisruptionBudget | `app.replicas: 2` |
| PostgreSQL 15 | StatefulSet, Service, 10 Gi PVC | `postgresql.enabled: true` |
| Qdrant 1.15 | StatefulSet, Service, 10 Gi PVC | `qdrant.enabled: true` |
| Ingress | Ingress with cert-manager annotation | host `travel.example.com` |
| TLS issuer | ClusterIssuer (Let's Encrypt production) | `tls.createClusterIssuer: true` |

Managed PostgreSQL or an existing Qdrant can replace the in-chart instances by setting `enabled: false` and `externalHost`.

Prerequisites on the cluster:
- An ingress controller matching `ingress.className` (default `nginx`).
- cert-manager installed.
- DNS for `ingress.host` pointing at the ingress controller.

Secrets are supplied either as a pre-created Secret (`app.existingSecret`) with keys `SPRING_DATASOURCE_PASSWORD`, `APP_JWT_SECRET`, and the chosen chat provider's key (`ANTHROPIC_API_KEY`, `OPENAI_API_KEY` or `KIMI_API_KEY`), or as values passed at install time. `llm.provider` selects the provider (default `none`), and `llm.<provider>.model` names its model (change request 1).

Corrections to the spec: the spec's Docker Compose file used `pg:` as a service name in `depends_on` while defining it as `postgres:`. Compose is kept for local development only, with service names corrected to match.

## 11. Testing

| Layer | Scope | Tooling |
|-------|-------|---------|
| Unit | Service logic, repositories, OTel propagators | JUnit 5 |
| Integration | Spring context with PostgreSQL and Qdrant | `@SpringBootTest`, Testcontainers (PostgreSQL 15, Qdrant 1.15) |
| Functional | Travel API, Qdrant add and search, RAG load and retrieve | JUnit 5 + Testcontainers |
| End-to-end | Plan generation, online tool integration | `TravelAgentE2E` |
| Non-functional | Load, latency, memory, error rate | k6 |
| Coverage gate | Line coverage of at least 80% for the bundle, `identity` and `chat`, on unit and integration data; the build fails below it (change request 2) | JaCoCo `check` in `verify` |
| Deployment | Helm lint and template render against a kind cluster | `helm lint`, `helm template`, `kubeconform` |

## 12. Acceptance Criteria

- [ ] Login returns a JWT; protected endpoints reject requests without one.
- [ ] Plan generation returns a structured plan via the agent.
- [ ] RAG load stores vectors in Qdrant; retrieve returns scored matches; both require admin.
- [ ] Travel details API returns the caller's plans only.
- [ ] Weather, hotel, and attraction tools return data; a tool failure leaves the rest of the plan intact.
- [ ] HTTPS serves the application with a Let's Encrypt certificate issued by cert-manager.
- [ ] Traces reach Jaeger for every request; metrics appear in Prometheus.
- [ ] Row-level security prevents a user from reading another user's plan.
- [ ] Unit and integration tests pass inside containers.
- [ ] k6 meets NFR-1 to NFR-10 at 1,000 concurrent users.
- [ ] `helm lint` and `helm template` pass; the release installs on a clean cluster.
- [ ] No production secrets in source or chart values.

## 13. Open Questions

1. Which embedding provider is the production default? Change request 2 (2026-12-25) configures OpenAI (the default) or Voyage AI; a local model is still open. The vector dimension depends on the answer.
2. Which hotel provider is contracted: Booking.com or Expedia?
3. Is an external PostgreSQL (managed) expected in production, or the in-chart instance?
4. Retention period for travel plans and chat history.
