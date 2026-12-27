# Practices Discovery Questions

Interview answers recorded from the human. Each answer accepted the suggested default from `aidlc/spaces/default/memory/org.md`.

## Q1. Way of Working

Should changes reach the main branch through a pull request? (Integration branch: main.)

- **Answer:** Changes reach main by pull request. Integration branch: main.

## Q2. Walking Skeleton

Build a thin end-to-end slice first? A walking skeleton is a minimal version that runs the whole way through, built first to prove the pieces connect before the real features go in.

- **Answer:** Yes. Build a thin end-to-end walking skeleton first.

## Q3. Testing Posture

Which testing approach should the team use?

- **Answer:** Methodology test-after. Ordering: implement each testable layer, then write and run its tests.

## Q4. Deployment

How should changes reach environments?

- **Answer:** Deploy to staging on every merge. Production requires a manual approval.

## Q5. Code Style

Which formatting and linting standards apply?

- **Answer:** The standard Java formatter and linter, run in CI. Java 21, Spring Boot.
