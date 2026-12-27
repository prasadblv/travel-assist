# Infrastructure Design: U2 Identity

> Unit: `u2-identity` (Bolt B2). Built by hand, outside the AI-DLC engine, on 2026-12-25. The engine did not route this unit.
> U2 adds no infrastructure. This record says what does not change, and the one CI line that does.

## What U2 adds

| Area | Change | Reason |
|---|---|---|
| Helm chart (`deploy/helm/travel-assistant/`) | None. Values, Secret, ConfigMap, Deployment, Service, Ingress, NetworkPolicy, and the PostgreSQL and Qdrant subcharts are as U1 left them | U2 needs no new setting, key, port, or route |
| Secrets | None. No new key. `OPENAI_API_KEY` etc. are unchanged. The fixture passwords (`TRAVELLER_PASSWORD`, `ADMINISTRATOR_PASSWORD`, dev profile) are the same variables U1 uses | Accounts are stored with a hash; no new secret is needed |
| Environment variables | None | As above |
| Database | No migration (no new table, column, or index). `app_user`'s existing unique constraints serve AC1.1.4 | `V1__skeleton.sql` (U1) already has what U2 needs |
| Container image (`Dockerfile`) | None | No new dependency |
| Public routes (ingress, `SecurityConfig.PUBLIC_PATHS`) | None. The Account view is inside `/chat` (BR1.31) | No new public address |
| CI (`.github/workflows/ci.yml`) | One line: the integration step now runs `Identity*IT` as well as `Skeleton*IT` | So the U2 integration test runs in CI (see below) |
| Management port (8081) and probes | None | No change to readiness or liveness |

## The CI line (decision D15)

Before:

```
./mvnw -q -B verify -Dit.test='com.travelassistant.integration.Skeleton*IT' -Dtest=NONE -DfailIfNoTests=false
```

After:

```
./mvnw -q -B verify -Dit.test='com.travelassistant.integration.Skeleton*IT,com.travelassistant.integration.Identity*IT' -Dtest=NONE -DfailIfNoTests=false
```

The first CI step, `./mvnw -B verify`, already runs every integration test, so the change matters for the integration step's own report only. It is recorded here because the file is U1's.

## Helm matrix (confirmation that nothing broke)

Run in this build with the chart unchanged. All 16 cases render (`helm template`, dev and prod, chat `none`, `openai`, `anthropic`, `kimi`, embedding `openai`, `voyage`); `helm lint` passes. Results are in `code-generation/code-summary.md`.

## Not changed, and why it matters

- The chart does not need a new key because accounts use the existing `app_user` table and the existing signing key.
- Production still refuses to start without its signing key and embedding key (U1 rules BR1.11, BR1.17); U2 does not weaken either.
