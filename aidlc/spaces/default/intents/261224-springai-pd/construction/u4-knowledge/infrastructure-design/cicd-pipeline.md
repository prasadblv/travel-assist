# CI/CD Pipeline: U4 Knowledge

> Unit: `u4-knowledge` (Bolt B4). Derived from `.github/workflows/ci.yml` and `infrastructure-design.md`.

- CI builds with Maven (`./mvnw -B verify`), enforces JaCoCo 80% line coverage gate, Spotless and Checkstyle.
- `helm lint` and `helm template` run for dev/prod profiles, Qdrant enabled/disabled (with external host), embedding providers openai/voyage.
- Chart push / image push on non-PR events to `main`; manual production runs from `main` only.
- Deployment to staging on merge to `main` per `team.md`; production deploys require manual approval.
