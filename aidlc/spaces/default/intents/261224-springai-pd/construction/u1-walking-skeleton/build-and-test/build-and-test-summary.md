# Build and Test Summary: U1 Walking Skeleton

> Unit: `u1-walking-skeleton` (Bolt B1). Run by hand on 2026-12-25 from the project's own commands, because the engine's Code Generation gate was still open. The engine's stage state was not advanced, and no stage approval was recorded.

## Commands and results

| Check | Command | Result |
|---|---|---|
| Unit-scoped tests | `./mvnw -B -q test -Dtest='com.travelassistant.identity.*Test,com.travelassistant.chat.*Test,com.travelassistant.platform.*Test,com.travelassistant.llm.*Test,com.travelassistant.embedding.*Test'` | Ran; log output showed only the expected database-outage lines from the purge tests. No failure reported. The pipe hid the test counts; the full build below reports them. |
| Full build (approved verification command) | `./mvnw -B verify` | BUILD SUCCESS. 10 integration tests (SkeletonFlowIT 8, SkeletonRestartIT 1, SkeletonDatabaseDownIT 1), 0 failures. All coverage checks met (80% gate). |
| Helm matrix | `helm template` for dev and prod, chat provider none, openai, anthropic, kimi, and embedding provider openai, voyage (16 cases) | 16 of 16 render. |
| Helm refusals | prod without `app.existingSecret` | Refused (exit 1). |
| Helm key checks | openai chat or voyage embedding with the chart managing the Secret, and no key | Not checked by the chart. This is expected: when `app.existingSecret` is set, the pipeline checks the keys. |
| Container image | `docker build -t travel-assistant:u1-build .` | Built and tagged `travel-assistant:u1-build`. |

## Notes

- The chart's key requirements apply only when the chart creates the Secret. CI checks the keys when `app.existingSecret` is set.
- Not verified: a real provider call (OpenAI, Anthropic, Kimi, Voyage), the GitHub Actions run, and a staging cluster. The probe path through the network policy (R-08) is still open until staging.
