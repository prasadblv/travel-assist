# Monitoring Design: U3 Planning

> Unit: `u3-planning` (Bolt B3). U3 adds monitoring for plan and conversation operations.

U3 inherits U1's request-level tracing (NFR12) and metrics (NFR14, O1.4). U3-specific metrics:
- `travel-agent.plan.created` — counter of plans created
- `travel-agent.plan.purged` — counter of plans purged by age
- `travel-agent.conversation.accessed` — gauge of conversation accesses