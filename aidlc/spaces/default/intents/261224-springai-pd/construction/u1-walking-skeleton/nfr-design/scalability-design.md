# Scalability Design: U1 Walking Skeleton

> Unit: `u1-walking-skeleton`. Built from `nfr-requirements/scalability-requirements.md` (SC1.1 to SC1.3).

- **Stateless replicas:** every request carries its identity in the token; no session store in memory (SC1.1).
- **Shared state in PostgreSQL:** revocation and the conversation are the only shared writes (SC1.2).
- **Replicas:** the Helm chart runs one replica by default and allows more through `replicaCount` (SC1.3).
- **Purge across replicas:** one run at a time through a PostgreSQL advisory lock (R1.4).
- **Signing key:** the same secret is mounted into every replica, so tokens are valid on any replica.
