# Performance Design: U2 Identity

> Unit: `u2-identity` (Bolt B2). Built from `nfr-requirements/performance-requirements.md` (P2.1 guard). Performance patterns that meet the requirement.

No U2-specific performance design beyond the shared application shell. BCrypt at cost 12 is the main cost per account creation or password change. No timing target was measured in this build (P2.1 marked Not measured).
