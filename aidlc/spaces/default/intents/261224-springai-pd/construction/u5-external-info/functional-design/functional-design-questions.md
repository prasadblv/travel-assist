# Functional Design Questions: U5 External Information

These questions shape the online-info unit: weather, hotel, and attraction adapters. Pick one letter per question.

## Q1. Are hotel rate limits and cost for Booking.com resolved?

A. No — rate limits and cost are open (OQ-2); resolved before the hotel adapter is built (Recommended)
B. Yes — rate limits and cost are known and documented
X. Other (please specify)

[Answer]: A

## Q2. Is each adapter's timeout configured separately?

A. Yes — each source has its own timeout (Recommended; one failure does not block others)
B. No — one shared timeout for all three sources
X. Other (please specify)

[Answer]: A

## Q3. Is online source data cached between requests?

A. No — all data is fetched live per request; nothing is stored (Recommended; BR5.6)
B. Yes — results are cached for a short TTL
X. Other (please specify)

[Answer]: A

## Q4. Is the hotel minimum rating range 1 to 5?

A. Yes — 1 to 5, with 4 as default (Recommended; AC5.2.1, AC5.2.2)
B. A different range (e.g., 0 to 5, or stars only)
X. Other (please specify)

[Answer]: A
