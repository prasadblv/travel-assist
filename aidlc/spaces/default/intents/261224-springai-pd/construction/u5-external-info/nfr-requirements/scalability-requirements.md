# Scalability Requirements: U5 External Information

> Unit: `u5-external-info` (Bolt B5). Built from `functional-spec` (BR5.4). U5 scales with the shared application shell; third-party source calls are per-request and not cached.

No U5-specific scalability requirements beyond the shared application-level targets (NFR8: 1,000 concurrent users; NFR9: 1,000 requests per second sustained). Each adapter call is independent and per-request.
