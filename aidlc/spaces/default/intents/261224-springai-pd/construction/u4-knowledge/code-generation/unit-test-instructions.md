# Unit Test Instructions: U4 Knowledge

> Unit: `u4-knowledge` (Bolt B4). **Built by hand, outside the AI-DLC engine.** Run from the workspace root `/Users/prasadblv/travel-agent`. Java 21 is needed: `export JAVA_HOME=$HOME/.m2/jdks/jdk-21.0.11+10/Contents/Home`.

## Unit tests (no Docker, no network)

Runs the 88 knowledge unit tests. Qdrant is replaced by a local JDK HTTP stub, the embedding provider and the catalogue by in-memory fakes.

```sh
./mvnw -q -B test -Dtest='com.travelassistant.knowledge.*Test'
```

Expected: all pass. Test classes: `TextChunkerTest`, `DocumentReaderTest`, `DocumentServiceTest`, `KnowledgeRetrievalServiceTest`, `KnowledgeAdminControllerTest`, `QdrantVectorStoreTest`, `KnowledgeStartupCheckTest`, `KnowledgePropertiesTest`, `KnowledgePageTest`.

## Integration test (needs Docker: PostgreSQL 15 and Qdrant 1.15.1 containers)

Runs `KnowledgeFlowIT` (7 tests). The embedding provider is a local deterministic stub; no paid call is made.

```sh
./mvnw -q -B verify -Dit.test='com.travelassistant.integration.Knowledge*IT' -Dtest=NONE -DfailIfNoTests=false
```

Expected: 7 tests pass. The test starts with the startup check on and fails if Qdrant does not start.

## Full build (the unit DoD)

```sh
./mvnw -B verify
```

Expected: Spotless, Checkstyle (0 violations), 344 unit tests, 28 integration tests, JaCoCo 0.80 gate met. Last run: BUILD SUCCESS.

## Chart checks

```sh
helm lint deploy/helm/travel-assistant --set app.image.tag=ci --set app.existingSecret=ci-secrets --set ingress.host=ci.example.test --set tls.acmeEmail=ci@example.test --set app.profile=dev --set qdrant.enabled=true
helm template ci deploy/helm/travel-assistant --set app.image.tag=ci --set app.existingSecret=ci-secrets --set ingress.host=ci.example.test --set tls.acmeEmail=ci@example.test --set app.profile=dev --set qdrant.enabled=true > /dev/null
helm template ci deploy/helm/travel-assistant --set app.image.tag=ci --set app.existingSecret=ci-secrets --set ingress.host=ci.example.test --set tls.acmeEmail=ci@example.test --set app.profile=dev --set qdrant.enabled=false --set qdrant.externalHost=qdrant.example.test > /dev/null
```

Repeat with `app.profile=prod`. Expected: lint reports 0 failed; both renders succeed. `qdrant.enabled=false` without `qdrant.externalHost` must fail with the required message.

## Manual check (screen)

Sign in as the administrator, open `/chat`, use the Knowledge base button: load a `.txt`, run a test query, replace it, delete it. The Traveller account must not see the button.
