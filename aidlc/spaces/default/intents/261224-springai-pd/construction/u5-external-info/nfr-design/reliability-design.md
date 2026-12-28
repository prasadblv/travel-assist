# Reliability Design: U5 External Information

> Unit: `u5-external-info` (Bolt B5). Built from `nfr-requirements/reliability-requirements.md` (BR5.4, BR5.5).

## Pattern P1 — Independent adapter failure handling
Weather, hotel, and attraction adapters are called independently. A failed source returns a Section with unavailable=true and a reason; the plan is still returned with other sections filled (BR5.4).

## Pattern P2 — Per-adapter timeout
Each adapter has its own timeout; a timeout is treated as source failure, not plan failure (BR5.5).
