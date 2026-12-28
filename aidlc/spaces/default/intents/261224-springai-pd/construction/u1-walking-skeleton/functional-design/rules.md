# Business Rules: U1 Walking Skeleton

> Unit: `u1-walking-skeleton`. The fenced `yaml` block is the source of truth for the rules. Each rule names its source requirement or story.

```yaml
rules:
  - id: BR1.1
    statement: A password is stored only as a BCrypt hash.
    category: constraint
    applies_to: User.passwordHash
    trigger: a password is saved (skeleton fixture, later U2 account creation)
    logic: IF a password is saved THEN store BCrypt(password) and never the plain value
    violation: the save is refused and nothing is stored
    source: FR1.3, AC1.4.1
  - id: BR1.2
    statement: A successful login returns a token that expires 60 minutes after it is issued.
    category: policy
    applies_to: login
    trigger: a login request with a correct username and password
    logic: IF credentials match THEN issue a signed token with expiry = issue time + 60 minutes
    violation: not applicable (a wrong password is BR1.3)
    source: FR1.2, A-6, AC1.2.1
  - id: BR1.3
    statement: A wrong username or password is refused without saying which was wrong.
    category: authorization
    applies_to: login
    trigger: a login request that does not match a stored user
    logic: IF username or password is wrong THEN respond 401 CREDENTIALS_INVALID and issue no token
    violation: 401 CREDENTIALS_INVALID
    source: AC1.2.2
  - id: BR1.4
    statement: A token that is invalid, expired, or revoked is refused.
    category: authorization
    applies_to: every request except login
    trigger: a request carries a Bearer token
    logic: IF token signature is invalid OR now > expiry OR tokenId in TokenRevocation THEN respond 401 TOKEN_INVALID (expiry is checked with the 60-second skew allowance of BR1.11); IF the TokenRevocation lookup cannot be completed (database unavailable) THEN respond 503 DATABASE_UNAVAILABLE (fail closed; no request is served on an unchecked token)
    violation: 401 TOKEN_INVALID; the user is asked to sign in again
    source: A-6, A-7, AC1.2.3
  - id: BR1.5
    statement: Every endpoint requires a token except the public routes listed here, which are the only unauthenticated routes. Public routes are `/`, `/chat`, `/index.html`, `/app.js`, `/app.css`, `/favicon.ico` and `/api/v1/login`. The management probes `/actuator/health/liveness` and `/actuator/health/readiness` are also unauthenticated, but only on the management port (8081); on the application port they require a token. Probe responses carry no user data.
    category: authorization
    applies_to: every endpoint; the public routes named in the statement are the only exceptions
    trigger: a request has no Authorization header and its path is not a public route
    logic: IF no Bearer token is present AND the path is not a public route (or a probe on the management port) THEN respond 401 TOKEN_MISSING
    violation: 401 TOKEN_MISSING
    source: FR1.4, AC1.3.1; change request 1 (review R-02 and R-03)
  - id: BR1.6
    statement: A request with a valid token is served.
    category: authorization
    applies_to: every endpoint except login
    trigger: a request carries a valid, unexpired, unrevoked token
    logic: IF token is valid THEN set Caller from its claims and serve the request
    violation: not applicable
    source: AC1.3.2
  - id: BR1.7
    statement: Sign-out ends the token at once.
    category: policy
    applies_to: logout
    trigger: a signed-in user calls logout
    logic: IF the request has a valid token THEN store its tokenId in TokenRevocation with its expiry and respond 204
    violation: a token that is already invalid gets 401 TOKEN_INVALID
    source: AC1.2.4
  - id: BR1.8
    statement: A revocation row is removed once its token would have expired.
    category: calculation
    applies_to: TokenRevocation
    trigger: the daily purge runs
    logic: IF now > expiresAt THEN delete the row
    violation: not applicable
    source: A-6, contract C9 and the TokenRevocation constraint
  - id: BR1.9
    statement: The skeleton applies no account lockout after failed sign-ins.
    category: policy
    applies_to: login
    trigger: repeated failed logins
    logic: IF credentials are wrong THEN respond 401 CREDENTIALS_INVALID, with no lockout (Q1 A)
    violation: not applicable
    source: Functional Design Q1 (answer A); lockout may be added later
  - id: BR6.1
    statement: A signed-out visitor sees the sign-in page.
    category: policy
    applies_to: the web app
    trigger: the app is opened with no valid token
    logic: IF no valid token THEN show the sign-in page
    violation: not applicable
    source: FR6.1, AC6.1.1
  - id: BR6.2
    statement: The minimal chat stores each exchange in the caller's own conversation and replies with a fixed message.
    category: policy
    applies_to: chat (skeleton)
    trigger: a signed-in user sends a message on /chat
    logic: IF message is non-empty THEN append the user message, append the fixed reply "Planning will arrive in a later release.", and return the reply
    violation: an empty message is refused with 400 VALIDATION_FAILED
    source: FR6.2 (in part), AC6.2.1 (skeleton part), Functional Design Q3 and Q5 (answers A)
  - id: BR1.13
    statement: If the database is unavailable, nothing is written, no token is accepted without a revocation check, and the caller gets a clear 503.
    category: constraint
    applies_to: every write (skeleton)
    trigger: a write fails because the database is unreachable
    logic: IF a write or a revocation lookup fails because the database is unreachable THEN roll back and respond 503 DATABASE_UNAVAILABLE
    violation: 503 DATABASE_UNAVAILABLE
    source: reliability R1.2
  - id: BR1.14
    statement: A password must be at least 12 characters, with at least one letter and one digit, whenever it is set, including fixture passwords.
    category: validation
    applies_to: password set (fixture, account creation, password change)
    trigger: a password is set
    logic: IF length < 12 OR no letter OR no digit THEN refuse with 400 PASSWORD_RULE; fixture passwords are checked at startup and the application does not start if they fail
    violation: 400 PASSWORD_RULE (or startup failure for the fixture)
    source: FR1.3, A-5, S1.11
  - id: BR1.10
    statement: Test accounts exist only in the development profile, created at startup from environment variables.
    category: policy
    applies_to: User (skeleton fixture)
    trigger: the application starts with the development profile
    logic: IF profile is development THEN create one TRAVELLER (username `dev-traveller`, password from `TRAVEL_APP_DEV_TRAVELLER_PASSWORD`) and one ADMINISTRATOR (username `dev-admin`, password from `TRAVEL_APP_DEV_ADMIN_PASSWORD`) if their usernames are absent; the operation is idempotent — re-running startup does not duplicate accounts or fail because they already exist. Never in the production profile. Passwords must satisfy BR1.14 (at least 12 characters, one letter, one digit); the application does not start if either password is missing or fails the rule in development.
    violation: the application does not start if either password is missing or fails the password rule in development
    source: Functional Design Q4 (answer A), NFR15
  - id: BR1.11
    statement: The token signing key comes from the environment, never from source. Tokens stay valid across a restart while the key is unchanged; changing the key invalidates existing tokens.
    category: constraint
    applies_to: token signing
    trigger: the application starts, or a token is issued or checked
    logic: IF the signing key is missing THEN the application does not start; tokens signed with a different key fail validation (401 TOKEN_INVALID); clock skew allowance is 60 seconds across replicas
    violation: 401 TOKEN_INVALID for tokens from before a restart
    source: NFR15, A-6, Functional Design Q2 (in-memory token)
  - id: BR1.12
    statement: A password change does not end existing tokens; they stay valid until they expire.
    category: policy
    applies_to: password change (U2 endpoint, through U1's user store)
    trigger: a traveller changes their password
    logic: IF password changed THEN the old password stops signing in (AC1.4.3); existing tokens are not revoked
    violation: not applicable
    source: AC1.4.3, A-6
  - id: BR6.3
    statement: A supplied conversation id must exist and belong to the caller.
    category: authorization
    applies_to: chat (skeleton)
    trigger: a chat request includes conversationId
    logic: IF conversationId is unknown THEN respond 404 NOT_FOUND; IF it belongs to another user THEN respond 403 NOT_OWNER
    violation: 404 NOT_FOUND or 403 NOT_OWNER; nothing is appended
    source: contract summary /chat/messages, FR2.3, AC2.3.2
  - id: BR1.15
    statement: One chat model provider is chosen by configuration. The default is none, which calls no model.
    category: policy
    applies_to: app.llm.provider (change request 1)
    trigger: the application starts
    logic: IF app.llm.provider is none THEN no model is called and the chat reply stays fixed (BR6.2); IF it is anthropic, openai or kimi THEN that provider's key, model, base URL, timeout and reply limit must be present, or the application does not start; IF the value is any other name THEN the application does not start. The key comes only from an environment variable and is never logged. OpenAI remains the embedding provider for the vector store (text-embedding-3-small, 1,536 dimensions), unchanged by this rule.
    violation: the application does not start with a clear message that names the setting and the environment variable, never the key value
    source: change request 1 (B1 to B6); NFR15, S1.5
  - id: BR1.16
    statement: A failed model call is reported with one of three stable codes, and the call is logged without its content.
    category: constraint
    applies_to: every model call (change request 1)
    trigger: a call to the chosen provider does not return a usable reply
    logic: IF the call runs past its timeout THEN respond with LLM_TIMEOUT; IF the provider cannot be reached, answers 429 or 5xx, or sends a reply with no text THEN respond with LLM_UNAVAILABLE; IF the provider refuses the request with another 4xx THEN respond with LLM_REJECTED. Logs carry the provider, the model, the outcome and the duration only; never the API key, the prompt or the reply text
    violation: the failure code is returned as a Problem Details error; no partial reply is shown
    source: change request 1 (B2 to B5); O1.2, S1.4
  - id: BR1.17
    statement: One embedding provider is chosen by configuration: openai (default) or voyage. Each provider serves fixed models at fixed dimensions, and the vector collection name carries the provider, the model and the dimension.
    category: policy
    applies_to: app.embedding.provider (change request 2); U4 collection opening
    trigger: the application starts; a vector collection is opened (U4)
    logic: IF the provider is openai THEN text-embedding-3-small at 1,536 dimensions is the required model; IF it is voyage THEN voyage-4 at 1,024 dimensions (voyage-3.5 is also accepted). Key rule (change request 3, Change 1): only the chosen embedding provider's key is required. IF the provider is openai THEN OPENAI_API_KEY is required, and an empty value stops startup; IF the provider is voyage THEN VOYAGE_API_KEY is required, and OPENAI_API_KEY is not required by this rule. The chat rule (BR1.15) adds its own requirement only when the chat provider is openai; the embedding rule never adds a second one. IF the provider name is unknown, the key is empty, the model or dimension is not served by that provider, or the base URL is not absolute, THEN the application does not start with a message that names the setting and the variable, never the key value. A switch of provider or model changes the vector space: the collection name changes with it, and a stored collection whose dimension differs from the configured one refuses start. The collection is rebuilt before the new provider is used (rebuild rule, code-summary.md, change request 2)
    violation: the application does not start (EMBEDDING_DIMENSION_MISMATCH for a dimension; a named setting otherwise); U4 refuses to open a collection of another dimension
    source: change request 2 (C1 to C7, C10, C11); requirements.md Technical (embedding model); CR1.4 is superseded for the choice of provider, not edited
  - id: BR1.18
    statement: Every embedding call names its input type, DOCUMENT or QUERY. A failed embedding call is reported with one of four stable codes, and the call is logged without its key or its text.
    category: constraint
    applies_to: every embedding call (change requests 2 and 3); the retrieval contract for U4
    trigger: a caller asks for embeddings; a call to the chosen embedding provider does not return a usable result
    logic: The embed operation takes the texts and an input type, and a call without a type does not compile. DOCUMENT is for texts stored for later retrieval; QUERY is for texts a user searches with. Voyage receives the type as input_type with the value document or query; OpenAI has no input-type field, so the type is not sent to it. IF the call runs past its timeout THEN EMBEDDING_TIMEOUT; IF the provider cannot be reached, answers 429 or 5xx, or sends a reply that is not usable THEN EMBEDDING_UNAVAILABLE; IF the provider refuses the request with another 4xx THEN EMBEDDING_REJECTED; IF a returned vector has another length than the configured dimension THEN EMBEDDING_DIMENSION_MISMATCH. Logs carry the provider, the model, the count, the outcome and the duration only; the input type may be logged, the texts never. U4 passes DOCUMENT on every call that stores a chunk and QUERY on every call that embeds a question; the choice is part of the retrieval contract, so U4 must not reuse one type for both
    violation: the failure code is raised to the caller; no partial result is returned
    source: change request 2 (C2 to C4); O1.2, S1.4
  - id: BR1.20
    statement: After successful login the SPA navigates client-side to /chat keeping the token in page memory; a full page reload returns to the sign-in page.
    category: policy
    applies_to: post-login navigation
    trigger: a successful login (BR1.2)
    logic: IF login succeeds THEN keep the issued token in page memory and navigate client-side to /chat without a full page navigation that would clear memory; IF the page is reloaded THEN show the sign-in page (no valid token in memory)
    violation: a full page navigation after login clears the token and forces re-sign-in
    source: Functional Design Q2 (answer A)

  - id: BR1.19
    statement: The build fails below 80% line coverage on the combined unit and integration data, for the whole bundle and for the identity and chat packages.
    category: constraint
    applies_to: ./mvnw -B verify (change request 2)
    trigger: the verify phase runs after the unit and integration tests
    logic: IF the bundle line coverage is below 0.80, OR the identity package or the chat package is below 0.80, THEN the build fails. No package is excluded to pass the gate, and the threshold is not lowered
    violation: BUILD FAILURE in verify, reported by the JaCoCo check
    source: change request 2 (C12); scope floor of the team practices (org.md, Testing Posture)
```

## Rules summary

| Rule | Category | Summary | Source |
|---|---|---|---|
| BR1.1 | constraint | BCrypt hash only | FR1.3 |
| BR1.2 | policy | 60-minute token | FR1.2, A-6 |
| BR1.3 | authorization | Wrong credentials give no hint | AC1.2.2 |
| BR1.4 | authorization | Invalid, expired, or revoked token refused | A-6, A-7 |
| BR1.5 | authorization | Token required except the public routes and the management probes | FR1.4, change request 1 |
| BR1.6 | authorization | Valid token served | AC1.3.2 |
| BR1.7 | policy | Sign-out revokes at once | AC1.2.4 |
| BR1.8 | calculation | Revocation rows expire | A-6 |
| BR1.9 | policy | No lockout in this release | Q1 |
| BR6.1 | policy | Sign-in page when signed out | AC6.1.1 |
| BR6.2 | policy | Fixed reply, stored in the conversation | FR6.2, Q3, Q5 |
| BR1.10 | policy | Test accounts in development only | Q4, NFR15 |
| BR1.14 | validation | Password rule, including fixture passwords | FR1.3, A-5 |
| BR1.13 | constraint | Database failure writes nothing; 503 | R1.2 |
| BR1.11 | constraint | Signing key from environment; restart invalidates tokens | NFR15, A-6 |
| BR1.12 | policy | Password change keeps tokens until expiry | AC1.4.3, A-6 |
| BR6.3 | authorization | Supplied conversation must exist and be owned | FR2.3, AC2.3.2 |
| BR1.15 | policy | Chat model provider chosen by configuration; none by default; unknown name stops start | change request 1 |
| BR1.16 | constraint | LLM_TIMEOUT, LLM_UNAVAILABLE, LLM_REJECTED; logs without key, prompt or reply | change request 1 |
| BR1.17 | policy | Embedding provider chosen by configuration (openai default, voyage); fixed model and dimension; only the chosen provider's key is required; collection name carries both; a mismatch refuses start | change requests 2 and 3 |
| BR1.18 | constraint | Every embedding call names DOCUMENT or QUERY (Voyage sends input_type, OpenAI does not); EMBEDDING_TIMEOUT, EMBEDDING_UNAVAILABLE, EMBEDDING_REJECTED, EMBEDDING_DIMENSION_MISMATCH; logs without key or text | change requests 2 and 3 |
| BR1.19 | constraint | Build fails below 80% line coverage on combined data (bundle, identity, chat) | change request 2 |
