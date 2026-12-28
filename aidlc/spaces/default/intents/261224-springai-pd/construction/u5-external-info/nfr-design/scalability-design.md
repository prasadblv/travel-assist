# Scalability Design: U5 External Information

> Unit: `u5-external-info` (Bolt B5). Built from `nfr-requirements/scalability-requirements.md`. No U5-specific scalability design.

U5 scales with the shared application shell (NFR8: 1,000 concurrent users; NFR9: 1,000 requests per second sustained). Each adapter call is independent and per-request.
