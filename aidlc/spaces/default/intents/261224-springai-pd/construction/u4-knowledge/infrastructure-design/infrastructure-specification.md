# Infrastructure Specification: U4 Knowledge

> Unit: `u4-knowledge` (Bolt B4). Helm and configuration design derived from `infrastructure-design.md` and NFR designs.

## Qdrant Infrastructure

- Qdrant StatefulSet and Service are declared in `deploy/helm/travel-assistant/templates/qdrant.yaml` (image `qdrant/qdrant:v1.15.1`, 10 GiB PVC, optional storage class).
- Application connects via `QDRANT_URL` (default `http://<qdrant-service>:<port>` when `qdrant.enabled=true`; `qdrant.externalHost` required when `qdrant.enabled=false`).
- `QDRANT_API_KEY` is optional via environment (`app.env` or external secret); chart creates no key.
- Qdrant NetworkPolicy (`<release>-travel-assistant-qdrant`) allows TCP 6333 from application pods (and `networkPolicy.probeCidr` if set). Rendered only when `networkPolicy.enabled` and `qdrant.enabled` are true.

## Application Configuration

| Setting | Env / Value | Default |
|---|---|---|
| `app.knowledge.collection-base` | `application.yml` | `knowledge_custom` |
| `app.knowledge.startup-check` | `KNOWLEDGE_STARTUP_CHECK` | `true` |
| `app.knowledge.qdrant.url` | `QDRANT_URL` | `http://localhost:6333` |
| `app.knowledge.qdrant.api-key` | `QDRANT_API_KEY` | empty |
| `app.knowledge.qdrant.timeout` | `application.yml` | `5s` |
| `app.knowledge.max-upload-bytes` | `application.yml` | `1048576` |

## NFR Design References

This specification implements constraints from `performance-design.md`, `security-design.md`, `scalability-design.md`, `reliability-design.md`, `observability-design.md`, and component mapping in `logical-components.md`. It references `infrastructure-design.md`, `functional-spec.md` and domain design `components` (`components.md`).
