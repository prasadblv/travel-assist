# Spring AI Travel Assistant Agent — Specification

> Document: `springai-travel-assistant-spec.md`
> Version: 1.0.0
> Status: Draft

---

## 1. Overview

### 1.1 Purpose
A production-grade Spring Boot application that serves as an intelligent travel assistant agent for AI-assisted planning, itinerary generation, and recommendation. The agent integrates a Retrieval-Augmented Generation (RAG) pipeline with Qdrant vector storage, exposes a travel-details API, and provides a tool layer for fetching relevant online information (weather, hotels, attractions). The system is fully observable via OpenTelemetry, deployable with PostgreSQL persistence and Qdrant as its vector index, testable across unit, functional, end-to-end, and non-functional layers. It includes user management with Spring Security and JWT authentication, a chat-based web UI for login and querying, and role-based access control for RAG API access.

### 1.2 Scope
- Backend service for travel-assistant agent logic.
- RAG pipeline for custom knowledge loading and retrieval.
- Travel-details REST API.
- Online information tool layer.
- PostgreSQL database with JPA.
- Qdrant vector database for embeddings.
- TLS encryption for all transport.
- OpenTelemetry observability instrumentation.
- Test suites in containers.
- Non-functional testing via k6.
- HTTP/2 support for efficient multiplexed transport.
- Docker Compose for local development.
- User management with Spring Security / JWT auth.
- Chat-based web UI for login and querying.
- Role-based access control for RAG API (admin-only).

---

## 2. Technology Stack

| Component | Technology | Version |
|-----------|-----------|---------|
| Framework | Spring Boot 4.x | 4.1.x |
| Language | Java 21 | 21 |
| Runtime | JVM | — |
| Database | PostgreSQL 15 | 15 |
| Vector DB | Qdrant VE (Qdrant 1.15) | 1.15 |
| API Framework | Spring Web | — |
| Observability | OpenTelemetry Java 1.16 | 1.16 |
| Test | JUnit 5, SpringBootTest | — |
| Non-functional | k6 (performance) | — |
| Container Test | Testcontainers Java | — |
| HTTP/2 Support | Spring Web | — |
| Docker | Docker/Kubernetes | — |

### 2.1 Spring Boot
- `spring-boot-starter-web` (REST API with HTTP/2).
- `spring-boot-starter-data-jpa` (PostgreSQL).
- `spring-boot-starter-validation` (validation).
- `spring-boot-starter-actuator` (health/metrics).
- `spring-boot-starter-security` (authentication + JWT).
- `spring-boot-starter-jwt` (JWT handling).
- `spring-boot-starter-cors` (API access control).
- `spring-boot-starter-aop` (aspect-based observability).
- `spring-boot-starter-data-vector` or native support (Qdrant client).
- `lombok` (optional).

### 2.2 PostgreSQL
- Connection pool: HikariCP.
- Migrations: Flyway.
- Roles: `travel_agent` for application, `readonly` for analytics.

### 2.3 Qdrant Vector Database
- Embedded or standalone; managed via Qdrant Server.
- Vector search for custom knowledge embedding.

### 2.4 OpenTelemetry
- `opentelemetry-api` + `opentelemetry-spring-boot-starter`.
- Trace propagation (W3C Trace Context / B3).
- Metrics export via `opentelemetry-exporter-brave`.
- Jaeger UI endpoint.

### 2.5 Qdrant Vector Client
- Spring Boot integration with Qdrant client (REST API for search + embeddings generation).

### 2.6 HTTP/2 Support
- Spring Web (not WebFlux for API, since WebFlux doesn't support HTTP/2 natively in the same way).
- Jetty or embedded Jetty with `server.toml` HTTP/2 support.
- TLS termination via Jetty.

### 2.7 User Management & Authentication
- Spring Security for authentication.
- JWT-based token handling for API access.
- User credentials stored in PostgreSQL.
- Role-based access control via `travel_agent`, `readonly`, and `admin` roles.

---

## 3. Architecture

```
┌─────────────────────────────────────────────────────────────────┐
│                        Spring AI Travel Assistant                  │
│                        (Spring Boot)                              │
└─────────────────────────────────────────────────────────────────┘
         │          ┌──────────────────┐          ┌──────────────────┐
         ▼          │    Travel Agent   │          │    Travel API    │
┌──────────────┐  ┌──────────────────┐  ┌──────────────────┐  ┌──────────────────┐
│  Agent Service│  │   Travel Details  │  │   Qdrant Vector   │  │   Travel API      │
│  (LLM + RAG) │  │   REST Endpoint   │  │   Index (Qdrant) │  │   (OpenAPI)      │
└──────────────┘  └──────────────────┘  └──────────────────┘  └──────────────────┘
         │          ┌──────────────────┐          ┌──────────────────┐
         ▼          │   Online Info     │          │    Qdrant Vector   │
┌──────────────┐  │   Tool Layer     │          │   Search Index    │
│  Weather     │  │   (Weather,      │          │   (PostgreSQL)   │
│  Hotel       │  │   Hotel,        │          │   Travel DB      │
│  Attraction │  │   Search, ...)  │          │   (PG)          │
└──────────────┘  └──────────────────┘          └──────────────────┘
         │          ┌──────────────────┐
         ▼          │    Observability  │
┌──────────────┐  │    OpenTelemetry  │
│  OTel Adapter │  └──────────────────┘
└──────────────┘
         │
         └────────────────┐
                        │
               ┌────────▼────────┐
               │  PostgreSQL     │
               │  (travel_agent) │
               └────────────────┘
```

### 3.1 Key Flows

1. **Travel Agent Service** (Spring AI Agent):
   - Receives a user intent (query, destination, constraints).
   - Generates a structured travel plan using an LLM over RAG-curated knowledge.
   - Persists/updates travel plans in PostgreSQL.

2. **RAG Pipeline**:
   - Custom knowledge loaded from a REST API endpoint (`KNOWLEDGE_LOAD_ENDPOINT`).
   - Embeddings generated per document.
   - Stored as Qdrant vectors.
   - Retrieved by semantic similarity at query time.

3. **Travel Details API**:
   - Read-heavy endpoints for plan, availability, reviews.

4. **Online Info Tool Layer**:
   - External tool for weather lookup.
   - External tool for hotel lookup.
   - External tool for attraction listing.

5. **Observability**:
   - OpenTelemetry trace/metric export.

6. **Security / Authentication**:
   - Spring Security + JWT authentication.
   - Role-based access control for RAG API (admin-only).

7. **Chat UI**:
   - Web-based login and query interface.
   - Admin-only access to RAG upload.

8. **TLS Support**:
   - All traffic over HTTPS (TLS 1.2+).
   - Custom domain + certificate via Let's Encrypt / ACME.

---

## 4. Component Specifications

### 4.1 Spring AI Travel Assistant Agent

- Built on Spring AI Agent.
- Orchestrates multi-step planning: intent classification → RAG retrieval → LLM generation → tool execution → output.
- Handles conversation state via context window.
- Persists user plans in PostgreSQL.

### 4.2 RAG API for Custom Knowledge Loading

- REST endpoint: `POST /api/v1/kb/load` accepts `{documents: string}` (JSON array) or via file.
- Stores in Qdrant vectors (after embedding).
- Supports `POST /api/v1/kb/retrieve` for retrieval testing.
- **Access control**: Admin-only via role check.

### 4.3 Qdrant Vector Database

- Primary storage for custom knowledge embeddings.
- Supports `add`, `search`, `delete`, `update` operations.
- Managed via Qdrant server.

### 4.4 Travel Details API

| Method | Path | Description |
|--------|------|-------------|
| GET | `/api/v1/travel/plans/{id}` | Fetch travel plan |
| GET | `/api/v1/travel/details` | Plan details (availability, reviews, etc.) |
| GET | `/api/v1/travel/search` | Search plans by destination/constraint |
| GET | `/api/v1/travel/available` | Available travel dates |
| GET | `/api/v1/travel/status` | Plan status |

### 4.5 Online Information Tools

| Tool | Purpose | Provider |
|------|---------|----------|
| Weather | Current/forecast weather | OpenWeatherMap API |
| Hotel | Hotel search by city, rating | Booking.com / Expedia API |
| Attractions | Nearby attractions | Google Places API |

### 4.6 TLS Support

- All traffic over HTTPS (TLS 1.2+).
- Custom domain + certificate via Let's Encrypt / ACME.
- Terminated at reverse proxy (NGINX or Apache).

### 4.7 Observability (OpenTelemetry)

- Traces: agent execution, RAG retrieval, embedding generation.
- Metrics: request latency, vector search hit ratio, embedding error rate.
- Tracing: B3 propagation, Jaeger.
- Metrics: `opentelemetry.travel-agent.requests`, `travel-agent.vector.search.ratio`.

### 4.8 Test Containers (Unit Testing)

- PostgreSQL (Testcontainers Java 3.1+).
- Qdrant (Testcontainers Java 3.1+).
- JUnit 5 `@SpringBootTest` for integration.

### 4.9 User Management & Authentication

- Spring Security for authentication and authorization.
- JWT-based token handling for API access.
- User credentials stored in PostgreSQL (username, password, email, roles).
- Password encryption at rest via BCrypt.
- Password strength validation.

### 4.10 Chat UI

- Web-based login and query interface.
- Login page: username, password form.
- Log in: returns JWT token.
- Query page: agent chat UI with travel plan display.
- **RBAC**: Admin role has full access to RAG API; regular users have limited access.

### 4.11 Deployment — Docker Compose

All components are orchestrated via Docker Compose for local development and staging. The `docker-compose.yml` defines three services:

| Service | Image | Purpose |
|---------|-------|--------|
| travel-app | Spring AI Travel Assistant | Spring Boot application with PostgreSQL and Qdrant |
| postgres | postgres:15 | PostgreSQL database |
| qdrant | qdrant:1.15 | Vector database |

```yaml
version: "3"
services:
  travel-app:
    build: .
    ports:
      - "8080:8080"
    environment:
      SPRING_PROFILES_ACTIVE: prod
      SPRING_DATASOURCE_URL: jdbc:postgresql://pg-pod:5432/travel_agent
      SPRING_KETASPIENT_SERVICE: qdrant
    depends_on:
      pg:
        condition: service_healthy
      qdrant:
        condition: service_healthy
    restart: unless-stopped

  postgres:
    image: postgres:15
    ports:
      - "5432:5432"
    volumes:
      - pgdata:/var/lib/postgresql/data
    restart: unless-stopped

  qdrant:
    image: qdrant:1.15
    ports:
      - "6333:6333"
    restart: unless-stopped

volumes:
  pgdata:
```

### 4.12 Startup Script

```bash
#!/bin/bash
# start.sh — Starts all services defined in docker-compose.yml

docker-compose -f docker-compose.yml up -d --build
echo "Travel Assistant Agent is running."
```

### 4.13 Stop Script

```bash
#!/bin/bash
# stop.sh — Stops all services gracefully

docker-compose -f docker-compose.yml down -v
echo "All services stopped."
```

---

## 5. Database — PostgreSQL

| Item | Value |
|------|-------|
| Database name | `travel_agent` |
| Rows per day (max) | 1,000,000 |
| Columns | `id`, `username`, `password_hash`, `email`, `role`, `created_at`, `last_login`, `travel_plan`, `status`, `last_updated_at`, `created_at` |
| Indexes | `travel_plan` (FULLTEXT), `status`, `role` |
| Connection pool | HikariCP, 10 min idle timeout |
| Migrations | Flyway |
| Roles | `travel_agent` (application), `readonly` for analytics |
| Encryption | RLS (row-level security) |

---

## 6. Qdrant Vector Database

| Item | Value |
|------|-------|
| Qdrant server | 1.15.x |
| Index type | HNSW (default) |
| Dimensions | 384 (float) |
| Batch size | 1000 |
| Collection | `knowledge_custom` |
| Embedding model | `text-embedding-3-small` (via OpenAI or local) |

---

## 7. RAG API

### 7.1 Load Custom Knowledge
- `POST /api/v1/kb/load`
- `body: { documents: ["..."], metadata: { author: "..." } }`
- Persists to Qdrant after embedding.
- **Access control**: Admin role required.

### 7.2 Retrieval Test
- `POST /api/v1/kb/retrieve`
- `body: { query: "Paris attractions", top_k: 5 }`
- Returns top-k vectors with similarity scores.
- **Access control**: Admin role required.

### 7.3 Embedding Provider
- OpenAI `text-embedding-3-small` (default).
- Fallback: local model.

---

## 8. Observability — OpenTelemetry

### 8.1 Trace Propagation
- W3C Trace Context injected into headers.
- B3 propagation adapter available.

### 8.2 Metrics
- `travel-agent.request.duration`
- `travel-agent.rg.search.duration`
- `travel-agent.embedding.error`
- `travel-agent.tool.called`
- `travel-agent.vector.search.ratio`

### 8.3 Tracing
- Jaeger UI available via `/actuator/prometheus` + OTel exporter.

---

## 9. Testing Strategy

| Layer | Strategy | Tool |
|-------|----------|------|
| Unit | JUnit 5 `Test` | JUnit 5 |
| Integration | `@SpringBootTest` | JUnit 5 |
| E2E | Custom `TravelAgentE2E` | JUnit 5 |
| Non-functional | k6 performance | k6 |

### 9.1 Unit Tests
- Service-layer logic.
- Repo interfaces.
- OpenTelemetry propagators.

### 9.2 Functional Tests
- Travel API endpoints.
- Qdrant vector add/search.
- RAG load/retrieve.

### 9.3 End-to-End Tests
- Full travel plan generation.
- Online tool integration.

### 9.4 Non-Functional (k6)
- Load testing: concurrency, latency, throughput.
- Memory under load.

---

## 10. Deployment

### 10.1 Containers
```yaml
version: "3"
services:
  app:
    build: .
    ports:
      - "8080:8080"
    environment:
      SPRING_PROFILES_ACTIVE: prod
      SPRING_DATASOURCE_URL: jdbc:postgresql://pg-pod:5432/travel_agent
      SPRING_KETASPIENT_SERVICE: qdrant
    depends_on:
      pg:
        condition: service_healthy
```

### 10.2 Runtime
- Java 21 JVM.
- Docker/Kubernetes.

---

## 11. Dependencies

```xml
dependencies:
  org.springframework.boot:spring-boot-starter
  org.springframework.boot:spring-boot-starter-web
  org.springframework.boot:spring-boot-starter-data-jpa
  org.springframework.boot:spring-boot-starter-validation
  org.springframework.boot:spring-boot-starter-actuator
  org.springframework.boot:spring-boot-starter-security
  org.springframework.boot:spring-boot-starter-jwt
  org.springframework.boot:spring-boot-starter-cors
  org.springframework.boot:spring-boot-starter-aop
  com.taikoao:opentelemetry-spring-boot-starter
  com.taikoao:opentelemetry-api
  com.taikoao:opentelemetry-svc-api
  com.qdrant:spring-boot-starter-qdrant
  io.k8s:spring-boot-starter-actuator
```

---

## 12. Configuration

| Property | Default | Description |
|----------|---------|-------------|
| `spring.datasource.url` | `jdbc:postgresql://localhost:5432/travel_agent` | PG connection |
| `spring.datasource.driver-class-name` | `org.postgresql.Driver` | |
| `spring.jpa.database-platform` | `org.hibernate.dialect.PostgreSQLDialect` | |
| `spring.security.failed.protected.resource` | `/api/v1/kb/*` | RRB protected |
| `spring.datasource.url` | `jdbc:postgresql://localhost:5432/travel_agent` | PG connection |
| `spring.datasource.driver-class-name` | `org.postgresql.Driver` | |
| `spring.jpa.database-platform` | `org.hibernate.dialect.PostgreSQLDialect` | |
| `otel.telemetry.exporter.otlp.grpc.addresses` | `otel-exporter-grpc` | |
| `otel.sampling.exclude` | `"error"` | |

---

## 13. Security & TLS

- Enforced HTTPS (TLS 1.2+).
- JWT auth on admin endpoints.
- Role-based access control for RAG API (admin-only).
- Row-level security in PostgreSQL.
- Certificate via Let's Encrypt.

---

## 14. Non-Functional Requirements

| Requirement | Target |
|-------------|--------|
| Response time (P95) | < 2s |
| Vector search latency | < 200ms |
| Embedding success | 99.5% |
| RAG retrieval top-k | 1.0 |
| Tool availability | 99.5% |
| TLS termination | Always on |
| Observability coverage | 100% traces |
| Concurrency | 1000+ |
| RAG API - memory per request | < 50MB |
| RAG API - p95 latency | < 500ms |
| Qdrant API - p95 latency | < 150ms |
| Travel API - p95 latency | < 800ms |
| Travel API - throughput | 10K req/s |
| k6 - memory under load | 100% |
| k6 - error rate at scale | < 0.5% |

---

## 15. Acceptance Criteria

- [ ] Travel plan generation via Spring AI agent.
- [ ] RAG API loads custom knowledge into Qdrant.
- [ ] Qdrant supports vector add/search.
- [ ] Travel details API returns plans.
- [ ] Online tools fetch weather/hotels/attractions.
- [ ] TLS enforced for all traffic.
- [ ] OpenTelemetry tracing & metrics.
- [ ] Spring Security JWT auth for user management.
- [ ] User credentials stored in database.
- [ ] Chat UI login/query working.
- [ ] RAG API access controlled by admin role.
- [ ] Unit tests pass in containers.
- [ ] Functional tests pass.
- [ ] k6 non-functional tests pass.
- [ ] PostgreSQL RLS enforced.
- [ ] No production secrets in source.

---

## 16. Appendix

- **Related files:** `springai-travel-assistant/src/main/java/...`
- **Reference guides:** Spring AI docs, Qdrant client, OpenTelemetry Java docs.
- **Next steps:** Write migration scripts, add CI pipeline.
