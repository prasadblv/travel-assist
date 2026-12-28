# Helm Chart: U3 Planning

> Unit: `u3-planning` (Bolt B3). Helm chart adds plan/conversation service deployment.

| Area | Change | Reason |
|---|---|---|
| Values | New replicas, resources for plan service | U3-specific sizing |
| Secrets | None (no new secrets) | N/A |
| Environment variables | SPRING_DATASOURCE_URL, PLAN_PURGE_CRON | U3 configuration |
| Database migration | New schemas: plans, conversations | U3-owned tables |
| Docker image | `travel-assistant-planner:latest` | U3 build output |
| Public routes | Ingress rules for /api/v1/plans and /api/v1/conversations | U3 routing |