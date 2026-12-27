# Scalability Requirements: U1 Walking Skeleton

> Unit: `u1-walking-skeleton`.

| ID | Requirement | Target |
|---|---|---|
| NFR3.1 (SC1.1) | The application is stateless between requests; the token carries identity | Required so Kubernetes can run several replicas |
| NFR3.2 (SC1.2) | Token revocation is stored in PostgreSQL, so every replica sees a sign-out | Required because revoked tokens must fail on every replica |
| NFR3.3 (SC1.3) | The skeleton runs on one replica by default; more replicas are allowed | Helm chart `replicaCount` value |

Note: the signing key is read from the environment, so every replica signs and checks with the same key (BR1.11). A key change ends all tokens, which is accepted for the skeleton.
