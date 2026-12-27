# Team Practices

> Affirmed by the human in the practices-discovery interview (Q1-Q5). Each section below states the affirmed answer. Framework defaults from `aidlc/spaces/default/memory/org.md` were offered as suggestions and accepted.

## Way of Working

- Changes reach main by pull request. Each Bolt lands on `main` through a pull request.
- **Integration branch**: main
- **Changes reach main**: by pull request

## Walking Skeleton

- Affirmed: build a thin end-to-end walking skeleton first. A walking skeleton is a minimal version that runs the whole way through, built first to prove the pieces connect before the real features go in.
- The skeleton is verified with the intent's human-authorized Construction Verification Command and needs the human's skeleton checkpoint approval before later Units proceed.

## Testing Posture

- **Methodology**: test-after
- **Methodology evidence**: Affirmed by the human in the interview (Q3): test-after was accepted as the suggested default.
- **Ordering**: Implement each testable layer, then write and run that layer's tests.
- Coverage and tooling notes: the scope coverage floors from org.md (80% line coverage for mvp, enterprise, feature, and infra scopes, with CI execution before merge) still apply. Coverage floors may not be weakened to make a step pass.

## Deployment

- Affirmed: deploy to staging on every merge to `main`.
- Affirmed: production deploys require a manual approval before they run.

## Code Style

- Affirmed: use the standard Java formatter and the standard Java linter, both run in CI. A failure blocks the pull request.
- Stack: Java 21, Spring Boot. Specific formatter and linter tool names are not yet chosen and are left to Code Generation.
