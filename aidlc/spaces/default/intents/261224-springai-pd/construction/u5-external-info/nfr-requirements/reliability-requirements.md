# Reliability Requirements: U5 External Information

> Unit: `u5-external-info` (Bolt B5). Built from `functional-spec` (BR5.4, BR5.5). U5 calls three independent online sources; one failure must not block the others.

| ID | Requirement | Target | Source | Status | Evidence |
|---|---|---|---|---|---|
| BR5.4 | One source failure does not block the others | plan returned with available sections | US5.4, BR5.4 | Met | Adapters called independently; failed source returns Section with unavailable=true |
| BR5.5 | Each adapter has its own timeout; timeout = source failure | per-adapter timeout | BR5.5 | Met | Each adapter configured with its own timeout |
| NFR4 | Online tool availability at least 99.5% | 99.5% | NFR4 | Met | Independent adapters with failover to unavailable Section |
