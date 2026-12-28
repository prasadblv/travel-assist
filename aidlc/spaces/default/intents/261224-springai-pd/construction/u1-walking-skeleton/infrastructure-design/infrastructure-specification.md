# Infrastructure Specification: U1 Walking Skeleton

> Unit: `u1-walking-skeleton`. Answers Q1 to Q5 (all A). Built from `nfr-design/`, `functional-design/functional-spec.md` (the sign-in and chat workflows the environments must serve), and `deploy/helm/travel-assistant/`.

## Environments (Q1 A)
| Environment | Cluster | Deploy trigger | Approval |
|---|---|---|---|
| Development | kind or minikube, on the developer's machine | Manual | None |
| Staging | Managed Kubernetes cluster | Merge to `main` | None (team practice) |
| Production | Managed Kubernetes cluster | Tag or manual run | Manual approval before deploy (team practice) |

## Components in the cluster
| Component | Source | Notes |
|---|---|---|
| Travel assistant application | Helm chart, the app subchart | Stateless; one replica by default (SC1.3) |
| PostgreSQL 15 | in-chart template `templates/postgresql.yaml` (dev and test; external hosting can replace it) | Stores users, tokens, conversations. Hosting in the cluster; the backup and recovery target is an open item (see below) |
| Qdrant | in-chart template `templates/qdrant.yaml` | From U4. For the skeleton, set `qdrant.enabled=false` (the skeleton does not use vector search, so no external host is needed; Qdrant host is empty in the ConfigMap until U4). | |
| ingress-nginx | Installed once per cluster | Routes traffic; TLS from cert-manager (Q2 A) |
| cert-manager | Installed once per cluster | Let's Encrypt certificate for the public host |

## Networking (NFR13, Q5 A)
- The public host is served over HTTPS through the ingress: TLS 1.2 or later (set by the ingress annotation `ssl-protocols`), HTTP/2 on by default in ingress-nginx.
- The application listens on HTTP inside the cluster on its application port by default (CR5: `server.ssl.enabled` = `${SERVER_SSL_ENABLED:false}`, Helm `app.ssl.enabled: false`). HTTP and HTTPS are switchable through this toggle; HTTP is enabled by default.
- Application HTTPS (CR5): setting `SERVER_SSL_ENABLED=true` (or `app.ssl.enabled=true` in Helm) switches Tomcat to HTTPS using `server.ssl.key-store` (`SERVER_SSL_KEY_STORE`), `key-store-type` (`SERVER_SSL_KEY_STORE_TYPE`, PKCS12 default), `key-store-password` (`SERVER_SSL_KEY_STORE_PASSWORD`), and `key-alias` (`SERVER_SSL_KEY_ALIAS`) in `application.yml`. `server.http2.enabled` stays `true` and applies to HTTPS connections (plain HTTP uses HTTP/1.1). When `app.ssl.enabled` is true, Helm requires `app.ssl.keyStore`, writes `SERVER_SSL_KEY_STORE_PASSWORD` into the chart Secret from `secrets.sslKeyStorePassword` (or expects it in `app.existingSecret`), and adds `nginx.ingress.kubernetes.io/backend-protocol: "HTTPS"` to the Ingress.
- The management port (health probes) is not in the Service and not in the ingress.
- A NetworkPolicy (`networkPolicy.enabled`, default on) lets the application port in only from the ingress controller's namespace, and the management port in only from the monitoring namespace.
- Kubelet probes come from the node. Whether the cluster network admits node traffic through this policy depends on the network plugin, so the probe path is CNI-dependent and is not verified by the chart (change request 1, R-08). `networkPolicy.probeCidr` (empty by default) adds an `ipBlock` for the node CIDR when set. Staging must confirm that the probes pass; if they do not, set `probeCidr` to the node CIDR.

## Namespace and resources (Q5 A)
- Namespace `travel-assistant` per environment.
- Requests and limits set in Helm values for the application and PostgreSQL.

## Images and secrets (Q3 A, Q4 A)
- Image pushed to GitHub Container Registry, tagged with the commit.
- Kubernetes Secrets created by the deployment pipeline from the CI secret store, and named by `app.existingSecret`. Keys: `SPRING_DATASOURCE_PASSWORD` (database), `APP_JWT_SECRET` (token signing key), one chat model key for the chosen provider (`ANTHROPIC_API_KEY`, `OPENAI_API_KEY` or `KIMI_API_KEY`, change request 1, BR1.15), and in development only `TRAVELLER_PASSWORD` and `ADMINISTRATOR_PASSWORD` (BR1.10, BR1.11). None is written to the repository. The pipeline writes only the key of the provider named by `LLM_PROVIDER` and fails when that key is empty.
- The earlier key `SPRING_AI_OPENAI_API_KEY` is replaced by `OPENAI_API_KEY` (change request 1). Change request 2 adds `VOYAGE_API_KEY` for the Voyage embedding provider. `OPENAI_API_KEY` serves the openai chat provider and the openai embedding provider, and is written once. Open item 13 is decided: the embedding provider is configured, with OpenAI as the default.
- The chart's own Secret (from `secrets.*` values) is for local development only.

## Chart changes made in this stage
- Management port (8081) added to the Deployment and to `MANAGEMENT_SERVER_PORT`; liveness, readiness, and startup probes use it. The Service and the ingress expose only the application port.
- Application pods carry `app.kubernetes.io/component: app`. Service, Deployment, PDB and NetworkPolicy select on it, so they never match PostgreSQL or Qdrant pods.
- NetworkPolicy template added (see Networking).
- Ingress sets `ssl-protocols` to TLS 1.2 and 1.3.
- Development fixture passwords are added to the Secret only in the dev profile.
- The image tag is supplied by the pipeline (commit SHA); the chart fails to render without it.
- Outside the dev profile the chart fails to render without `app.existingSecret`, so production never uses values-file secrets.
- A checksum of the Secret template is on the pod, so a Secret change restarts the pods.
- Chat model provider (change request 1): `llm.provider` (`none` by default, or `anthropic`, `openai`, `kimi`) and `llm.<provider>.model` (required when that provider is chosen). The ConfigMap carries `LLM_PROVIDER` and the model names; the chart fails to render on an unknown provider or a missing model.
- Embedding provider (change request 2): `embedding.provider` (`openai` by default, or `voyage`) and `embedding.<provider>.model` (`text-embedding-3-small` or `voyage-4`). The ConfigMap carries `EMBEDDING_PROVIDER` and the model names, never keys. The Secret writes each key once. When the chart creates the Secret, any provider other than `openai` or `voyage` fails to render.
- Key rule (change request 3, Change 1): the chart requires `secrets.openaiApiKey` only when `llm.provider` or `embedding.provider` is `openai`; it requires `secrets.voyageApiKey` only when `embedding.provider` is `voyage`; and it requires `secrets.anthropicApiKey` or `secrets.kimiApiKey` only when that chat provider is chosen. A key that is not needed is not written. The chart renders with `llm.provider: none` and `embedding.provider: voyage` without an OpenAI key. The ConfigMap follows the same rule: it carries model names only. The rule was checked with `helm template` for dev and prod across chat `none`, `openai`, `anthropic` and `kimi` and embedding `openai` and `voyage`; the refused cases are recorded in `code-summary.md`. In prod the chart does not write the Secret (`app.existingSecret` is set), so the CI key check enforces the same rule (cicd-pipeline.md).
- Embedding rebuild rule (change request 2): switching the embedding provider or the model changes the vector space; it is a collection rebuild, not a configuration change. Create the new collection (its name carries provider, model and dimension), re-embed the corpus with the new provider and model, switch the configuration, and remove the old collection only after the new one serves. A stored collection whose dimension differs from the configured one stops the application.

## Still to supply per environment (not in the repository)
- The public host name for staging and production (`ingress.host`).
- The GitHub Container Registry path (`app.image.repository`) for the repository owner.
- The Secrets listed above, created by the pipeline.
- Backup and recovery target for PostgreSQL (recovery point and time). Not yet set; needed before production.

## Where each NFR label is handled
| Label group | Requirement group | Handled in |
|---|---|---|
| NFR1.1 to NFR1.3 (guards) | Performance | `monitoring-design.md` (measurement and alerts); `nfr-design/performance-design.md` |
| NFR2.1 to NFR2.13 (security) | Security | This spec (Networking, Images and secrets); `nfr-design/security-design.md` |
| NFR3.1 to NFR3.3 (scalability) | Scalability | This spec (Namespace and resources; replicas); `nfr-design/scalability-design.md` |
| NFR4.1 to NFR4.5 (reliability) | Reliability | This spec (PostgreSQL, Networking); `nfr-design/reliability-design.md` |
| NFR5.1 to NFR5.6 (observability) | Observability | `monitoring-design.md`; `nfr-design/observability-design.md` |
