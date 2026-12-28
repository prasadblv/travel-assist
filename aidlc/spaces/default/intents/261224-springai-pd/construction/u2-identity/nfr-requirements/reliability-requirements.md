# Reliability Requirements: U2 Identity

> Unit: `u2-identity` (Bolt B2). Built from `functional-spec` (BR1.13) and `rules` (BR1.28). Built by hand, outside the AI-DLC engine, on 2026-12-25. Sources: U1's NFR records (reliability R1.x as NFR4.x).

| ID | Requirement | Target | Source | Status | Evidence |
|---|---|---|---|---|---|
| NFR4.6 (R2.1) | A refused account write changes nothing; a failed write leaves no partial account | every refusal happens before the one write | BR1.28, BR1.13, R1.2 | Met (write path); Inherited (503 mapping) | `JdbcUserStoreTest.changePasswordRefusesAWeakPasswordBeforeAnythingIsWritten`; `AccountControllerTest.aDatabaseOutageReturns503AndChangesNothing`. The 503 mapping is U1's `GlobalExceptionHandler`; the U1 integration test `SkeletonDatabaseDownIT` covers the same handler on the sign-in path, not the account endpoints |
| NFR4.7 (R2.2) | Two concurrent creations of the same username or email yield one account | one row per username and email | BR1.21, R1.2 | Met (by constraint) | Unique constraints `app_user_username_key` and `app_user_email_key` (V1 migration, U1); the store maps the violated constraint to the field (`JdbcUserStoreTest.createNamesTheEmailFieldWhenTheEmailConstraintIsViolated`). No concurrent-load test was run |
