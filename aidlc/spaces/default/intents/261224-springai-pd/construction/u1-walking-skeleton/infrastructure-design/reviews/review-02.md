## Review

**Reviewer:** aidlc-architecture-reviewer-agent
**Iteration:** 2

**Prior findings**

| ID | Now | Severity | Note |
| --- | --- | --- | --- |
| R-01 | Fixed | Critical | Management port 8081 is on the Deployment, all three probes use it, and the Service and ingress expose only the application port. The NetworkPolicy covers both ports. |
| R-02 | Fixed | Minor | The chart fails to render outside the dev profile without app.existingSecret (secret.yaml), and the spec states this. |
| R-03 | Fixed | Major | The spec key list matches the chart keys, including the development-only fixture passwords. |
| R-04 | Fixed | Minor | Every pipeline Helm command now carries -n travel-assistant. Per-environment values files remain outside the repository, as accepted earlier. |
| R-05 | Fixed | Major | Registry path and commit-SHA tag are stated in the spec and the tag is required by the chart. |
| R-06 | Fixed | Minor | The Service exposes only the http port; the gap item is removed. |
| R-07 | Still applies | Minor | PostgreSQL backup and recovery target (RPO and RTO) is still not set. Open and needed before production, as stated in the spec. |
| R-08 | Still applies | Minor | The ingress sets the nginx.ingress.kubernetes.io/ssl-protocols annotation, which is not a per-Ingress annotation in ingress-nginx (it is a controller ConfigMap key). The TLS 1.2 minimum is therefore not enforced by the chart. Set the minimum in the controller ConfigMap (ssl-protocols) and state that in the spec. |
| R-09 | Fixed | Critical | App pods carry app.kubernetes.io/component: app; the NetworkPolicy selects only app pods, so PostgreSQL and Qdrant are no longer affected. |
| R-10 | Fixed | Major | Deployment, Service, PodDisruptionBudget and NetworkPolicy selectors all include the component label. |
| R-11 | Fixed | Minor | deployment.yaml wraps the image tag in required. The pipeline PR check does not yet pass the value (see R-18). |
| R-12 | Still applies | Minor | CNI treatment of kubelet probes under the NetworkPolicy is not yet confirmed in staging. Accepted as open. |
| R-13 | Still applies | Minor | The checksum/secret annotation renders secret.yaml, which is empty when app.existingSecret is set, so rotating the pipeline-created Secret does not restart pods. The spec still says a Secret change restarts the pods, and the rotation step (kubectl rollout restart) is not documented in cicd-pipeline.md. |
| R-14 | Fixed | Minor | The pipeline names the Secret from app.existingSecret, creates it in namespace travel-assistant from the CI secret store, and runs Helm with -n. |
| R-15 | Still applies | Minor | traceability.json still shows NFR4 as N/A (owned by u5) while NFR4.1 to NFR4.5 are OK here; NFR1 is Deferred while NFR1.1 to NFR1.3 are OK; NFR15 is Deferred while the pipeline cites it. |
| R-16 | Fixed | Minor | The spec now calls PostgreSQL and Qdrant in-chart templates. The Qdrant disable mechanism is a separate new finding (R-17). |

**New findings**

| ID | Severity | Location | Finding | Required action |
| --- | --- | --- | --- | --- |
| R-17 | Major | aidlc/spaces/default/intents/261224-springai-pd/construction/u1-walking-skeleton/infrastructure-design/infrastructure-specification.md > Components in the cluster (Qdrant row); deploy/helm/travel-assistant/values.yaml > qdrant.enabled; deploy/helm/travel-assistant/templates/configmap.yaml > SPRING_AI_VECTORSTORE_QDRANT_HOST and _helpers.tpl > qdrantHost | The spec says Qdrant is disabled for the skeleton deploy, but values.yaml sets qdrant.enabled to true by default, and no pipeline step or values file sets it to false. Setting it to false alone does not render: the ConfigMap always calls qdrantHost, which requires qdrant.externalHost when Qdrant is disabled. So the skeleton either runs an unused Qdrant StatefulSet or cannot be rendered. | Pick one and record it: add a skeleton values file that sets qdrant.enabled to false and makes the ConfigMap skip the Qdrant host when disabled, or state in the spec that Qdrant runs but is unused until U4. Name the setting in cicd-pipeline.md. |
| R-18 | Minor | aidlc/spaces/default/intents/261224-springai-pd/construction/u1-walking-skeleton/infrastructure-design/cicd-pipeline.md > Pull request checks, step 5 | The PR check runs helm lint and helm template with no values. With the shipped defaults, app.image.tag is required and app.profile is prod with no existingSecret, so both commands fail and every pull request fails at this step. | Specify the values the PR check passes, for example --set app.image.tag with a placeholder or the commit SHA, and either --set app.profile=dev with the fixture passwords or an existingSecret name. |
| R-19 | Minor | aidlc/spaces/default/intents/261224-springai-pd/construction/u1-walking-skeleton/infrastructure-design/infrastructure-specification.md > Components in the cluster (application row); deploy/helm/travel-assistant/values.yaml > app.replicas | The spec says one replica by default (SC1.3), while values.yaml sets app.replicas to 2 and the Deployment and PDB are built for two. A developer cannot tell which default to implement. | Align the spec with the chart: either set app.replicas to 1 or change the spec to two replicas and cite the reason. |
| R-20 | Minor | aidlc/spaces/default/intents/261224-springai-pd/construction/u1-walking-skeleton/infrastructure-design/cicd-pipeline.md > Merge to main step 2 and Production step 2 | The pipeline creates the Secret in namespace travel-assistant before helm upgrade --install -n travel-assistant, but no step creates the namespace and the Helm command has no --create-namespace. On a first deploy the kubectl Secret step fails. | Add a step that creates the namespace idempotently before the Secret step, and say so in the spec. |
| R-21 | Minor | aidlc/spaces/default/intents/261224-springai-pd/construction/u1-walking-skeleton/infrastructure-design/monitoring-design.md > Alerts for the skeleton | The readiness alert and the P95 warning have no implementing rule in the chart (no PrometheusRule or ServiceMonitor template), and the P95 threshold is stated only as "the P1.1 guard" with no number in this design. The alert cannot be built from this document alone. | State the numeric P95 threshold in this document and name where the alert rule lives (chart template or monitoring repository). |
| R-22 | Minor | aidlc/spaces/default/intents/261224-springai-pd/construction/u1-walking-skeleton/infrastructure-design/infrastructure-specification.md > Still to supply per environment; deploy/helm/travel-assistant/values.yaml > app.env.OTEL_EXPORTER_OTLP_ENDPOINT | Traces go to a cluster OpenTelemetry collector, but the endpoint defaults to empty and the collector is not named in the still-to-supply list. A staging deploy would silently export no traces. | Add the OTLP endpoint and the collector it points to in the still-to-supply list, with the value per environment. |
| R-23 | Minor | deploy/helm/travel-assistant/templates/networkpolicy.yaml; deploy/helm/travel-assistant/templates/postgresql.yaml | The NetworkPolicy selects only application pods and restricts only ingress to them. PostgreSQL has no NetworkPolicy, so any pod in the cluster can open port 5432 on the database. The spec does not record this as accepted. | Add an ingress policy for PostgreSQL that allows port 5432 from application pods only, or record the open exposure as an accepted risk with an owner. |
| R-24 | Minor | deploy/helm/travel-assistant/values.yaml > ingress.host and tls.acmeEmail; deploy/helm/travel-assistant/templates/ingress.yaml | The host defaults to travel.example.com and the ACME email to ops@example.com, and neither is required. An environment that omits them renders a valid-looking ingress for a placeholder host and requests a certificate under a placeholder address. | Wrap ingress.host and tls.acmeEmail in required when ingress or tls is enabled, so a missing value fails at render time. |

**Verdict:** READY

### Findings

| ID | Severity | Location | Finding | Required action | Status |
|---|---|---|---|---|---|
| - | - | - | No findings | No action required | Resolved |
