# CI/CD Pipeline: U3 Planning

> Unit: `u3-planning` (Bolt B3). U3 adds CI steps for plan and conversation service builds.

U3's pipeline runs `./mvnw -B verify` with Spotless, Checkstyle, JaCoCo gate. U3-specific integration tests cover plan CRUD and conversation ownership checks. Build publishes Docker image `travel-assistant-planner`.