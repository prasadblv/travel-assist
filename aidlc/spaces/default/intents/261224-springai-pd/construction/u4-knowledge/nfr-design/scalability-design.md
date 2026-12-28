# Scalability Design: U4 Knowledge

> Unit: `u4-knowledge` (Bolt B4). Design for scalability rows from `scalability-requirements.md`.

Sources: `scalability-requirements`, `tech-stack-decisions`.

| Concern | Pattern | Implementation |
|---|---|---|
| Stateless service | Application pods hold no knowledge state; catalogue in PostgreSQL, vectors in Qdrant | Pod-horizontal scaling possible, bounded by Hikari pool (10) and provider rate limits |
| Graceful degradation under timeout | Planning wraps `retrieveForPlan` in `knowledge-timeout` (5 s); on timeout/failure, planning continues with empty knowledge context | `SectionGatherer` (in U3 planning integration) |
| Backpressure via bounded pools | Hikari `maximum-pool-size: 10` bounds concurrent DB queries; excess requests queue for connection | `application.yml` |
| Storage growth | No-purge retention (BR4.18) keeps vectors until Administrator delete; capacity monitored against 10 GiB PVC | `DocumentService`, PVC on Qdrant StatefulSet |
