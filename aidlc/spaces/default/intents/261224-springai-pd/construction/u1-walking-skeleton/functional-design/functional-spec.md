# Functional Specification: U1 Walking Skeleton

> Unit: `u1-walking-skeleton`. This file is the source of truth for the workflows and the token state machine. Built from `unit-of-work.md` and `requirements.md` (FR1, FR6), with the component ownership from `components.md`. `entities.md` and `rules.md` hold the data and the rules it refers to.
> Stories covered (acceptance criteria in `inception/user-stories/stories.md`): US1.2, US1.3, US1.4 (storage part), US6.1, US6.2 (minimal chat part). AC6.2.1 is covered here for the skeleton only; the full query page is U3.

## Workflow 1: Sign in (US1.2, US6.1)

1. The visitor opens the app. No valid token: show the sign-in page (BR6.1).
2. The visitor enters a username and password and submits.
3. Check the credentials against the stored BCrypt hash (BR1.1).
4. If they match: issue a token expiring 60 minutes later (BR1.2), return it, and open `/chat`.
5. If they do not match: return 401 CREDENTIALS_INVALID with no hint which part was wrong (BR1.3). Stay on the sign-in page.

## Workflow 2: Use a protected endpoint (US1.3)

1. A request arrives.
2. If the path is a public route (`/`, `/chat`, `/index.html`, `/app.js`, `/app.css`, `/favicon.ico`, `/api/v1/login`), or a management probe on the management port, skip the token check (BR1.5, change request 1).
3. If there is no Bearer token: 401 TOKEN_MISSING (BR1.5).
4. Validate the token: signature, expiry, and revocation (BR1.4). If any check fails: 401 TOKEN_INVALID.
5. Build the Caller from the token claims (BR1.6) and serve the request.

## Workflow 3: Sign out (US1.2)

1. The signed-in user calls logout with a valid token.
2. Store the token id in TokenRevocation with its expiry (BR1.7).
3. Respond 204. The browser clears the token from page memory (Q2 A).
4. Any later request with that token gets 401 TOKEN_INVALID.

## Token hand-over and page reloads (Q2 A)

1. After a successful login, the token is held in page memory and the app moves to `/chat` in the same page; the token is sent as a Bearer header on every call.
2. A reload clears page memory, so the visitor lands on the sign-in page and signs in again. This is the cost of Q2 A and is accepted for the skeleton.
3. Any call that returns 401 (TOKEN_INVALID or TOKEN_MISSING) clears the token and shows the sign-in page with "Please sign in again."
4. A password change (AC1.4.3) does not end existing tokens (BR1.12).

## Test accounts (Q4 A)

At startup in the development profile, the application creates one TRAVELLER (username `dev-traveller`, password from `TRAVEL_APP_DEV_TRAVELLER_PASSWORD`) and one ADMINISTRATOR (username `dev-admin`, password from `TRAVEL_APP_DEV_ADMIN_PASSWORD`) if their usernames are absent. The operation is idempotent: re-running startup does not duplicate accounts or fail because they already exist. Passwords must satisfy BR1.14 (at least 12 characters, one letter, one digit); the application does not start if either password is missing or fails the rule. Production starts without them.

## Workflow 4: Minimal chat (US6.2 in part)

1. A signed-in user opens `/chat` and sends a message.
2. An empty message is refused with 400 VALIDATION_FAILED.
3. If a conversationId is sent, it must exist and belong to the caller (BR6.3): unknown gives 404 NOT_FOUND, another user's gives 403 NOT_OWNER. If none is sent, create a Conversation owned by the caller (Q5 A).
4. Append the user message and the fixed reply "Planning will arrive in a later release." (BR6.2).
5. Return the reply and the conversationId.

## Token state machine (TokenRevocation and expiry)

```
          issued (login, BR1.2)
                 |
                 v
              VALID ---- now > expiry --------> EXPIRED (refused, BR1.4)
                 |
           logout (BR1.7)
                 |
                 v
             REVOKED ---- now > expiry ------> removed (BR1.8)
```

- A VALID token is served (BR1.6).
- An EXPIRED or REVOKED token is refused with 401 TOKEN_INVALID (BR1.4).
- A REVOKED row is removed once the token would have expired (BR1.8).

## Derived view: sign-in and chat sequence

```mermaid
sequenceDiagram
  participant B as Browser
  participant S as Sign-in
  participant C as Chat
  B->>S: POST /api/v1/login
  S-->>B: 200 token (60 min)
  B->>C: POST /api/v1/chat/messages (Bearer)
  C-->>B: 200 fixed reply
  B->>S: POST /api/v1/logout (Bearer)
  S-->>B: 204
```

Text fallback: the browser logs in and gets a token; it sends a chat message with the token and gets the fixed reply; it logs out and gets 204.

## Screens

| Screen | Behaviour |
|---|---|
| Sign-in (Screen 1) | Username and password fields; error text under the form (Workflow 1) |
| Minimal chat (`/chat`) | One message box, one reply area, no plan (Workflow 4) |

## Chat model provider (change request 1, BR1.15, BR1.16)

- `app.llm.provider` selects one chat model: `none` (default; the chat reply stays fixed and no model is called), `anthropic`, `openai`, or `kimi`.
- The chosen provider's key, model, base URL, timeout (60 s) and reply limit (1,024 tokens) must be set, or startup stops with a message naming the setting and the environment variable, never the key value. An unknown provider name stops startup.
- A failed model call is classified as one of three codes: `LLM_TIMEOUT` (the call ran past its timeout), `LLM_UNAVAILABLE` (the provider cannot be reached, answers 429 or 5xx, or sends no text), or `LLM_REJECTED` (the provider refused the request with another 4xx). No partial reply is shown. No U1 endpoint calls a model, so no HTTP status is attached yet; U3 sets the status when it wires the call (proposed: 504, 503 and 502).
- OpenAI remains the embedding provider for the knowledge base; this section does not change it.

## Embedding provider (change request 2, BR1.17, BR1.18, BR1.19)

- `app.embedding.provider` selects one embedding provider: `openai` (default; `text-embedding-3-small` at 1,536 dimensions, the required model) or `voyage` (`voyage-4` at 1,024 dimensions). Claude chat has no embeddings API, and Anthropic's guide points to Voyage AI. Kimi (Moonshot) publishes no embeddings endpoint, so it is not an option.
- The chosen provider's key comes from `OPENAI_API_KEY` or `VOYAGE_API_KEY`. Startup stops, with a message that names the setting and the variable and never the value, when the provider name is unknown, the key is empty, the model or dimension is not served, the base URL is not absolute, the timeout is not positive, or the batch size is outside 1 to 1,000.
- Key rule (change request 3, Change 1): only the chosen embedding provider's key is required. With `openai`, `OPENAI_API_KEY` is required; with `voyage`, `VOYAGE_API_KEY` is required and `OPENAI_API_KEY` is not. The chat rule (BR1.15) adds its own requirement when the chat provider is `openai`; the embedding rule never adds a second one. The same rule holds in the Helm chart and the CI key checks (infrastructure-specification.md, cicd-pipeline.md).
- Input type (change request 3, Change 2, BR1.18): every embedding call names `DOCUMENT` (texts stored for retrieval) or `QUERY` (texts a user searches with). The type is a required argument, so a call cannot omit it. Voyage receives it as `input_type` (`document` or `query`); OpenAI has no such field and does not receive it. U4 passes `DOCUMENT` for stored chunks and `QUERY` for questions, on every call.
- Switching provider or model changes the vector space. The collection name carries the provider, the model and the dimension, and a stored collection of another dimension refuses start. The rebuild rule is in `code-summary.md`. U1 has no collection; U4 applies the check.
- No U1 endpoint embeds text. U4 (Knowledge) is the only caller.
- Failed calls are classified as `EMBEDDING_TIMEOUT`, `EMBEDDING_UNAVAILABLE` or `EMBEDDING_REJECTED` (BR1.18). A vector of another length than configured is `EMBEDDING_DIMENSION_MISMATCH`.
- The build fails below 80% line coverage on the combined unit and integration data, for the bundle and for the `identity` and `chat` packages (BR1.19).

## Errors

| Case | Response |
|---|---|
| Wrong username or password | 401 CREDENTIALS_INVALID |
| No token | 401 TOKEN_MISSING |
| Expired, revoked, or invalid token | 401 TOKEN_INVALID |
| Empty chat message | 400 VALIDATION_FAILED |
| Unknown conversation | 404 NOT_FOUND |
| Database unavailable | 503 DATABASE_UNAVAILABLE; nothing is written, and no token is accepted without its revocation check |
| Password does not meet the rule | 400 PASSWORD_RULE (A-5) |
| Another user's conversation | 403 NOT_OWNER |
| Chat model call timed out | LLM_TIMEOUT (BR1.16); HTTP status set by U3 when it calls a model |
| Chat model unavailable | LLM_UNAVAILABLE (BR1.16); HTTP status set by U3 |
| Chat model refused the request | LLM_REJECTED (BR1.16); HTTP status set by U3 |
| Embedding call timed out | EMBEDDING_TIMEOUT (BR1.18); HTTP status set by U4 when it calls the embedding client |
| Embedding provider unavailable or sent an unusable reply | EMBEDDING_UNAVAILABLE (BR1.18); HTTP status set by U4 |
| Embedding provider refused the request | EMBEDDING_REJECTED (BR1.18); HTTP status set by U4 |
| Embedding dimension does not match the configuration or the stored collection | EMBEDDING_DIMENSION_MISMATCH (BR1.17, BR1.18); the application does not start, or U4 refuses to open the collection |
| Embedding provider settings unusable at startup | The application does not start, with a message naming the setting (BR1.17) |
