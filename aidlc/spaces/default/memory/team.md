# Team-Level Rules

> This team's affirmed practices and corrections. Loaded after `org.md` as
> strict-additive guidance.
> Populated by the practices-discovery affirmation gate. Edit at the gate,
> not directly.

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

## Guard Policy

<!-- Affirmed by the team. Mode: strict, relaxed, or off. Strict here holds for every intent, whatever one person asks in chat; relaxed or off here applies to every intent whose policy came from its scope, unless project.md or the person sets another; changing this line changes it. A section under the retired Change Control heading, written by an earlier release, is still read. -->

## Deployment

- Affirmed: deploy to staging on every merge to `main`.
- Affirmed: production deploys require a manual approval before they run.

## Code Style

- Affirmed: use the standard Java formatter and the standard Java linter, both run in CI. A failure blocks the pull request.
- Stack: Java 21, Spring Boot. Specific formatter and linter tool names are not yet chosen and are left to Code Generation.
## Forbidden

<!-- Team-specific forbidden patterns -->

## Mandated

<!-- Team-specific mandates -->

## Corrections

<!-- Self-learning loop appends here. -->
