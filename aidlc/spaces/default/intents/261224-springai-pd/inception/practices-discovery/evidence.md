# Practices Discovery Evidence

## Participants and inputs

- **Lead (aidlc-pipeline-deploy-agent).** Lead draft from `aidlc/spaces/default/memory/org.md` (the five matching sections) as suggested defaults. Integration in Step 5 with the completed interview.
- **Support agents:** not dispatched for this run. The lead worked alone (no contribution files).
- **Brownfield evidence:** none. Greenfield project.
- **Not read:** `team.md`, `project.md`, and other memory layers.

## Interview decisions

| Question | Area | Affirmed answer |
|---|---|---|
| Q1 | Way of Working | Changes reach main by pull request. Integration branch: main. |
| Q2 | Walking Skeleton | Yes: build a thin end-to-end walking skeleton first. |
| Q3 | Testing Posture | Methodology test-after. Ordering: implement each testable layer, then write and run its tests. |
| Q4 | Deployment | Deploy to staging on every merge; production requires a manual approval. |
| Q5 | Code Style | Standard Java formatter and linter, run in CI. Java 21, Spring Boot. |

All five answers accept the suggested org.md defaults.

## Open uncertainties

1. **Formatter and linter tool names not chosen.** Q5 names the standard Java formatter and linter, but not specific tools. Code Generation decides them.
2. **Production approver not named.** Q4 requires a manual approval for production but does not identify who approves it.
3. **Skeleton scope.** Q2 affirms a walking skeleton. Its exact end-to-end boundary is decided at Construction, against the Construction Verification Command.
4. **Commit reference.** The workspace is not a git repository, so the timestamp records `none` as the commit.
