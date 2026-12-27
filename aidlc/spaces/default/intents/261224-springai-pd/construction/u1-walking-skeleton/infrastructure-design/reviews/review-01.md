## Review

**Reviewer:** aidlc-architecture-reviewer-agent
**Iteration:** 1

**Prior findings**

| ID | Now | Severity | Note |
| --- | --- | --- | --- |
| R-01 | Fixed | Critical | Management port 8081 is in the Deployment, all three probes use it, and the Service and ingress expose only the application port. NetworkPolicy template added for both ports. The new NetworkPolicy has a selector defect (see R-09). |
| R-02 | Still applies | Minor | The spec now states that the chart Secret is development-only and that `app.existingSecret` is the pipeline path. The chart still builds the Secret from `secrets.*` values when `app.existingSecret` is empty, in any profile, and does not refuse to render in production. Downgraded from Major because the spec now states the intended path. |
| R-03 | Fixed | Major | The spec key list matches the chart: `SPRING_DATASOURCE_PASSWORD`, `APP_JWT_SECRET`, `SPRING_AI_OPENAI_API_KEY`, and development-only `TRAVELLER_PASSWORD` and `ADMINISTRATOR_PASSWORD`. |
| R-04 | Still applies | Minor | Per-environment values files and host are documented as supplied outside the repository, which is accepted. The pipeline Helm commands still carry no `-n travel-assistant`, so a release would land in the default namespace. |
| R-05 | Fixed | Major | Registry path and commit-SHA tag are in the spec gap list, and `values.yaml` says the pipeline sets the tag. The pipeline text does not name the `--set app.image.tag` call (see R-11). |
| R-06 | Fixed | Minor | The Service gap item is removed. The Service exposes only the `http` port. |
| R-07 | Still applies | Minor | The "open items" reference now resolves to the still-to-supply list. The PostgreSQL backup and recovery target is stated as open and needed before production. No target is recorded yet. |
| R-08 | Fixed | Minor | The ingress sets `nginx.ingress.kubernetes.io/ssl-protocols` to TLSv1.2 and TLSv1.3. The NFR label mapping is in the spec. Per-ID "OK" rows still rest on group-level mapping (see R-15). |

**New findings**

| ID | Severity | Location | Finding | Required action |
| --- | --- | --- | --- | --- |
| R-09 | Critical | deploy/helm/travel-assistant/templates/networkpolicy.yaml > spec.podSelector; templates/postgresql.yaml and templates/qdrant.yaml > pod labels | The NetworkPolicy selects every pod with the labels `name` and `instance`. PostgreSQL and Qdrant pods carry those same labels, so the policy applies to them. Its ingress rules allow only 8080 from the ingress namespace and 8081 from the monitoring namespace. Port 5432 (PostgreSQL) and port 6334 (Qdrant gRPC) from the application pods are therefore denied. Once the policy is applied, the application cannot reach its database, and the walking skeleton cannot sign in or store a conversation. | Give the application pods their own component label (for example `app.kubernetes.io/component: app`) and select on it in the Deployment, Service, PodDisruptionBudget and NetworkPolicy. Add ingress rules that allow 5432 from the application pods to PostgreSQL and 6334 and 6333 from the application pods to Qdrant. Verify with a `helm template` check that the NetworkPolicy selects only application pods. |
| R-10 | Major | deploy/helm/travel-assistant/templates/deployment.yaml > spec.selector; service.yaml > spec.selector; pdb.yaml > spec.selector | The Deployment selector, the Service selector and the PodDisruptionBudget selector all match the PostgreSQL and Qdrant pods too. Kubernetes does not support overlapping controller selectors reliably. The PodDisruptionBudget with `minAvailable: 1` counts the database and vector pods, so it does not protect the two application replicas as the spec intends. | Use the component label from R-09 in every selector: the Deployment, the Service, the PodDisruptionBudget and the NetworkPolicy. Then each selector matches only its own pods. |
| R-11 | Minor | deploy/helm/travel-assistant/templates/deployment.yaml > image line; infrastructure-specification.md > Chart changes made in this stage (last bullet) | The spec says the chart refuses to render without the image tag. The Deployment has no `required` check, so an empty tag renders as `repository:` with no tag. `helm lint` and `helm template` in the pull request checks pass on it, and the failure appears only at pod start. | Wrap the tag in `required` in deployment.yaml (for example `required "app.image.tag is required" .Values.app.image.tag`). Add a `--set app.image.tag` line to the pipeline Helm commands in cicd-pipeline.md. |
| R-12 | Minor | infrastructure-specification.md > Networking (last bullet) | The spec says kubelet probes are allowed by the cluster network. NetworkPolicy treatment of node-originated probe traffic depends on the CNI plugin. Some plugins drop it, and the management port would then fail every probe and restart the pods. | Record the CNI used by the managed cluster and confirm in staging that probes pass with the policy on. If the CNI drops node traffic, add an `ipBlock` rule for the node CIDR on the management port. |
| R-13 | Minor | deploy/helm/travel-assistant/templates/configmap.yaml; deployment.yaml > checksum/config annotation | The rollout checksum covers only the ConfigMap. A change to the pipeline-created Secret, such as a rotated JWT signing key or database password, does not restart the pods, so they keep the old value until the next rollout. | Add a checksum annotation over the Secret or its data when the chart manages it. For an existing Secret, document a manual rollout (`kubectl rollout restart`) as the rotation step in cicd-pipeline.md. |
| R-14 | Minor | cicd-pipeline.md > Merge to main step 2 and Production step 2 | The pipeline does not describe creating the Kubernetes Secret named by `app.existingSecret` from the CI secret store. Its creation, namespace and rotation are not stated. The `-n travel-assistant` option is also absent (see R-04). | Add a pipeline step that creates or updates the Secret in the `travel-assistant` namespace from the CI secret store before the Helm upgrade, and name the command and its inputs. |
| R-15 | Minor | construction/u1-walking-skeleton/infrastructure-design/traceability.json (NFR4, NFR15, NFR1 and their sub-IDs); infrastructure-specification.md > Where each NFR label is handled; cicd-pipeline.md > Secrets | The status rows conflict. NFR4 is "N/A, owned by u5-external-info", yet NFR4.1 to NFR4.5 are "OK" against this spec and the mapping table assigns them here. NFR1 is "Deferred", yet NFR1.1 to NFR1.3 are "OK". NFR15 is "Deferred" in traceability, yet the pipeline cites NFR15 as handled. | Align the parent and child status rows so each ID has one owner. Where a child ID is handled here, set the parent to the matching owner. Where it is deferred, change the child row to "not covered here". |
| R-16 | Minor | infrastructure-specification.md > Components in the cluster (PostgreSQL row, Qdrant row); Chart.yaml | The spec calls PostgreSQL and Qdrant "the postgresql subchart" and "the qdrant subchart". Chart.yaml declares no dependencies, and both are in-chart templates. Qdrant is enabled by default while the spec says the skeleton does not use it. | Describe them as in-chart templates. Either set `qdrant.enabled` to false for the skeleton or state in the spec that Qdrant runs but is unused until U4. |

**Verdict:** NOT-READY

### Findings

| ID | Severity | Location | Finding | Required action | Status |
|---|---|---|---|---|---|
| - | - | - | No findings | No action required | Resolved |
