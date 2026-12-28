# Observability Design: U5 External Information

> Unit: `u5-external-info` (Bolt B5). Built from `nfr-requirements/observability-requirements.md` (NFR12, NFR14, O1.4). U5 inherits U1's observability wiring.

U5 inherits U1's observability: request filter wraps every request (NFR12, 100% trace coverage); metrics keyed by route template (NFR14). U5 defines `travel-agent.tool.called` for each adapter call (O1.4).
