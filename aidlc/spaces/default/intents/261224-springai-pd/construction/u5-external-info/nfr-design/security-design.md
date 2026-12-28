# Security Design: U5 External Information

> Unit: `u5-external-info` (Bolt B5). Built from `nfr-requirements/security-requirements.md` (BR5.1–BR5.7, NFR15). U5 calls third-party APIs through contract C8.

## Pattern P1 — No secrets in source
Provider API keys (OpenWeatherMap, Booking.com, Google Places) come from environment variables via Helm/CI. Never logged.

## Pattern P2 — Independent adapter failure
Each adapter is called independently; one failure does not block the others (BR5.4).
