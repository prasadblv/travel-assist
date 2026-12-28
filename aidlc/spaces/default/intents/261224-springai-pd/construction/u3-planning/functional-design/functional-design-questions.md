# Functional Design Questions: U3 Planning

These questions shape the planning unit: chat, plan generation, saved plans, and plan details. Pick one letter per question.

## Q1. Is the minimum hotel rating fixed at 4, or configurable per request?

A. Fixed at 4, range 1 to 5 (Recommended; mockups confirm default 4)
B. Configurable per request with a default of 4
X. Other (please specify)

[Answer]: A

## Q2. Are availability and reviews populated from real data sources?

A. No — both return "none found" until a data source is confirmed (Recommended; open item in contract design)
B. Yes — availability from a booking source, reviews from a ratings source
X. Other (please specify)

[Answer]: A

## Q3. Is plan status limited to draft/planned/cancelled?

A. Yes — exactly those three values (Recommended; matches US3.3)
B. Additional statuses such as completed or archived
X. Other (please specify)

[Answer]: A

## Q4. Is conversation history limited to 30 days with hard delete?

A. Yes — hard delete after 30 whole days (Recommended; assumption A-4, FR7.1)
B. Soft delete kept for audit
X. Other (please specify)

[Answer]: A
