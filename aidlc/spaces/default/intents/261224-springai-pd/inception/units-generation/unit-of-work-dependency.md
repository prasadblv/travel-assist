# Unit Dependencies: Spring AI Travel Assistant

> Stage: Units Generation. The fenced `yaml` block is the machine-readable source for downstream batch fan-out. The prose below describes the same graph.

## Dependency graph

```yaml
units:
  - name: u1-walking-skeleton
    kind: service
    depends_on: []
  - name: u2-identity
    kind: service
    depends_on: [u1-walking-skeleton]
  - name: u3-planning
    kind: service
    depends_on: [u1-walking-skeleton, u4-knowledge, u5-external-info]
  - name: u4-knowledge
    kind: service
    depends_on: [u2-identity]
  - name: u5-external-info
    kind: service
    depends_on: []
```

## Prose view

- `u1-walking-skeleton` depends on nothing. It is the first unit to build.
- `u2-identity` depends on `u1-walking-skeleton`, because it uses the `TokenService` (contract C5) for caller identity.
- `u4-knowledge` depends on `u2-identity`, because administrator operations check the Administrator role (Identity).
- `u5-external-info` depends on nothing. It can be built at the same time as `u2-identity` or `u4-knowledge`.
- `u3-planning` depends on `u1-walking-skeleton` (chat, sign-in, and the `Caller` identity), `u4-knowledge` (internal retrieval for plans), and `u5-external-info` (weather, hotels, attractions).

The graph is acyclic.

## Integration points

| From | To | Integration | Style |
|---|---|---|---|
| u2-identity | u1-walking-skeleton | Extends the token and sign-in code | In-process (Q5 A) |
| u4-knowledge | u2-identity | Administrator role check | In-process |
| u3-planning | u1-walking-skeleton | Caller identity and chat (TokenService) | In-process |
| u3-planning | u4-knowledge | Internal retrieval for plans | In-process |
| u3-planning | u5-external-info | Online data for plans | In-process |

## Parallel development opportunities

- After `u1-walking-skeleton`: `u2-identity` and `u5-external-info` can be built in parallel.
- After `u2-identity`: `u4-knowledge` can start. `u5-external-info` can still be in progress.
- `u3-planning` starts only after `u4-knowledge` and `u5-external-info` are done.

## Build sequence

Dependencies set what may run in parallel; this sequence is the order the units are built in, one line per step:

1. `u1-walking-skeleton`
2. `u2-identity` and `u5-external-info` (in parallel)
3. `u4-knowledge`
4. `u3-planning`

## Skeleton note

The walking skeleton is `u1-walking-skeleton`. The resolved DAG puts it first, and it runs end to end before any later unit starts.
