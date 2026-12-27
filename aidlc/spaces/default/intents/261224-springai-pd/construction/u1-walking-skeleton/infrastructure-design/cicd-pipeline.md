# CI/CD Pipeline: U1 Walking Skeleton

> Unit: `u1-walking-skeleton`. Team practice: pull requests into `main`; deploy to staging on merge; manual approval for production; standard Java formatter and linter in CI.

## Pull request checks (every change)
1. Format check with the standard Java formatter.
2. Lint with the standard Java linter; failure blocks the pull request.
3. Build and unit tests for the unit. `./mvnw -B verify` runs the JaCoCo gate (change request 2): the build fails below 80% line coverage for the bundle, for `identity` and for `chat`, on the combined unit and integration data. No package is excluded.
4. Integration test against a PostgreSQL 15 service container: login, token check, sign-out, and the chat reply.
5. Helm lint and `helm template` for the chart.
6. The verification command for the walking skeleton (the intent's command, chosen at the B1 checkpoint).

## Merge to `main`
1. Build the container image and push it to GitHub Container Registry, tagged with the commit. The push runs on every event except pull requests (merge, version tag, and manual run), so a manual production run deploys an image that exists (review R-01).
2. Create the Secret named by `app.existingSecret` in namespace `travel-assistant` from the CI secret store (Q4 A), then deploy with `helm upgrade --install -n travel-assistant` using the staging values file (host name and image tag = commit SHA).
3. Smoke test: sign in, send a message, get the fixed reply, sign out.

## Production
1. Triggered by a version tag, or by a manual run from `main` only (review R-01). A manual run from another branch does not offer production.
2. Manual approval (team practice) before the Helm upgrade, which runs with `-n travel-assistant` and the production values file.
3. Same smoke test after the deploy; rollback is `helm rollback` to the previous revision.

## Secrets
- Read from the CI secret store only. Nothing secret in the repository or in logs (NFR15).
- The chat model key is chosen by the repository variable `LLM_PROVIDER` (none, anthropic, openai, kimi) and read from `ANTHROPIC_API_KEY`, `OPENAI_API_KEY` or `KIMI_API_KEY` secrets (staging and production). The step fails when the chosen key is empty. The models are repository variables (`ANTHROPIC_MODEL`, `OPENAI_MODEL`, `KIMI_MODEL`) passed to Helm (change request 1).
- The embedding key is chosen by the repository variable `EMBEDDING_PROVIDER` (`openai` by default, or `voyage`) and read from the `OPENAI_API_KEY` or `VOYAGE_API_KEY` secret (staging and production, change request 2). The one key check covers the chat provider and the embedding provider. Each key is written once, and the step fails when the chosen key is empty. `OPENAI_API_KEY` serves both when both are openai.
- Key rule (change request 3, Change 1): the OpenAI key is required only when `LLM_PROVIDER` or `EMBEDDING_PROVIDER` is `openai`; the Voyage key only when `EMBEDDING_PROVIDER` is `voyage`; each chat key only when its provider is chosen. The staging and production steps apply that rule and fail on an empty required key. With `EMBEDDING_PROVIDER` set to `voyage` and `LLM_PROVIDER` set to `none`, the step writes `VOYAGE_API_KEY` only.
- Switching the embedding provider or model is a collection rebuild, not a variable change: see the embedding rebuild rule in `infrastructure-specification.md`.
