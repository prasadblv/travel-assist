# User Stories

Personas: P1 Traveller, P2 Administrator (see `personas.md`).
Priorities: Must Have (MH), Should Have (SH), Could Have (CH).
Each story lists the requirements it covers (FR and NFR IDs from `requirements.md`).
Refused requests: 401 when the caller is not signed in or the token is invalid or expired; 403 when the caller is signed in but lacks the role or ownership.

## US1. Accounts and login (feature area: accounts)
Covers: FR1.1, FR1.2, FR1.3, FR1.4

### US1.1. Account created by an administrator (MH)
As an administrator, I want to create a traveller's account, so that only approved people can use the assistant.

- AC1.1.1. Given I am signed in as an administrator, When I create an account with a username, email, and password, Then the account exists and the traveller can sign in with it.
- AC1.1.2. Given I am signed in as a traveller, When I try to create an account, Then the request is refused with 403.
- AC1.1.3. Given I enter a password shorter than 12 characters, or with no letter, or with no digit, When I create the account, Then it is refused and the message says which rule failed.
- AC1.1.4. Given a username or email address already belongs to an account, When I create another account with it, Then the request is refused with a message that names the duplicate field, and no second account is created.

### US1.2. Sign in and receive a token (MH)
As a traveller, I want to sign in with my username and password, so that I can use the assistant.

- AC1.2.1. Given valid credentials, When I sign in, Then I receive a signed token that expires 60 minutes after it is issued (assumption A-6), and I am taken to the query page.
- AC1.2.2. Given invalid credentials, When I sign in, Then I see an error and no token is issued.
- AC1.2.3. Given a token that expired 60 minutes after it was issued, When I call an endpoint with it, Then the request is refused with 401 and I am asked to sign in again.
- AC1.2.4. Given I sign out, When I call an endpoint with the token I had, Then the request is refused with 401.

### US1.3. Protected access (MH)
As a traveller, I want every page except the sign-in page to require me to be signed in, so that my plans stay private.

- AC1.3.1. Given I have no token, When I call any endpoint except sign-in, Then the request is refused with 401.
- AC1.3.2. Given a valid token, When I call an endpoint, Then the request is served.

### US1.4. Set and store passwords (MH)
As a traveller, I want my password checked and stored securely, so that a stolen database does not reveal it.
Covers: FR1.3

- AC1.4.1. Given I set a password that meets the strength rule (A-5), When it is saved, Then the database stores a BCrypt hash and not the password.
- AC1.4.2. Given I set a password shorter than 12 characters, or with no letter, or with no digit, When I save it, Then it is refused and the stored value is unchanged.
- AC1.4.3. Given a traveller changes their own password, When the change is saved, Then the old password no longer signs them in and the new one does.

## US2. Trip planning (feature area: planning)
Covers: FR2.1, FR2.2, FR2.3, FR2.4

### US2.1. Plan a trip from a request (MH)
As a traveller, I want to describe a trip in plain language, so that I get a structured plan for it.

- AC2.1.1. Given I give a destination, dates, and constraints, When I submit the request, Then I receive a plan with destination, dates, days, and sections for weather, hotels, and attractions.
- AC2.1.2. Given the request is missing a destination, When I submit it, Then I am asked for the missing detail and no plan is created.

### US2.2. Use the knowledge base in a plan (MH)
As a traveller, I want plans to draw on the travel knowledge the administrators loaded, so that advice is grounded in curated material.

- AC2.2.1. Given a knowledge document naming three museums in Paris has been loaded, When I plan a trip to Paris, Then the plan's attractions section names at least one of those three museums.
- AC2.2.2. Given no matching knowledge exists, When I plan a trip, Then the plan is still produced from the request alone.

### US2.3. Conversation context (SH)
As a traveller, I want the assistant to remember what I said earlier in the same conversation, so that I do not repeat myself.

- AC2.3.1. Given I refer to a previous message in the same conversation, When I continue it, Then the assistant answers with that earlier context.
- AC2.3.2. Given I start a new conversation, When I ask a question, Then messages from my earlier conversations are not used as context.

### US2.4. Save a plan (MH)
As a traveller, I want each generated plan saved to my account, so that I can return to it.

- AC2.4.1. Given a plan is generated, When it completes, Then it is saved under my account.

## US3. Saved plans (feature area: planning)
Covers: FR4.1, FR4.2, FR4.3, FR4.4, FR4.5

### US3.1. View one of my plans (MH)
As a traveller, I want to open a plan I saved, so that I can review it.

- AC3.1.1. Given I own the plan, When I open it, Then I see its full contents.
- AC3.1.2. Given I do not own the plan, When I try to open it, Then I am refused with 403.

### US3.2. Search my plans (SH)
As a traveller, I want to search my plans by destination or constraint, so that I can find an earlier trip.

- AC3.2.1. Given I have plans for several destinations, When I search for one destination, Then only my matching plans are listed.
- AC3.2.2. Given I search for a destination that only another user has planned, When results are shown, Then none of that user's plans appear.

### US3.3. Dates and status (SH)
As a traveller, I want to see the available dates and the status of a plan, so that I know what is still open.

- AC3.3.1. Given a plan, When I view its status, Then I see one status value from the set: draft, planned, or cancelled.
- AC3.3.2. Given a plan with a travel window, When I view available dates, Then the dates within the window are listed.

### US3.4. Plan details with availability and reviews (MH)
As a traveller, I want to see the details of my plan, including its availability and reviews, so that I can judge the trip before I book elsewhere.

- AC3.4.1. Given I own a plan, When I request its details, Then the response includes the availability and reviews fields for that plan, each with a value or the explicit text "none found".
- AC3.4.2. Given I do not own the plan, When I request its details, Then the request is refused with 403.

## US4. Knowledge base (feature area: knowledge base)
Covers: FR3.1, FR3.2, FR3.3, FR3.4

### US4.1. Load documents (MH)
As an administrator, I want to load travel documents with their metadata, so that the assistant can use them.

- AC4.1.1. Given I am an administrator, When I load a document, Then it is stored and becomes retrievable.
- AC4.1.2. Given I am a traveller, When I try to load a document, Then the request is refused with 403.
- AC4.1.3. Given I load a document, When it is stored, Then its vector has 1,536 dimensions and it is stored in the collection `knowledge_custom`.

### US4.2. Test retrieval (MH)
As an administrator, I want to run a test query against the knowledge base, so that I can check that the right documents come back.

- AC4.2.1. Given a query, When I run retrieval without a top-k value, Then I see the 5 best matches with similarity scores, highest first. When I set top-k, Then I see that many matches (at most 20).
- AC4.2.2. Given I am a traveller, When I try to run retrieval, Then the request is refused with 403.

### US4.3. Update and remove documents (SH)
As an administrator, I want to update or delete a knowledge document, so that outdated material is not used.

- AC4.3.1. Given a stored document, When I update it, Then retrieval returns the updated content.
- AC4.3.2. Given a stored document, When I delete it, Then it no longer appears in retrieval results.

## US5. Online information (feature area: online tools)
Covers: FR5.1, FR5.2, FR5.3, FR5.4

### US5.1. Weather in a plan (MH)
As a traveller, I want current and forecast weather in my plan, so that I can pack for the trip.

- AC5.1.1. Given a destination and dates, When the plan is generated, Then it includes the weather for those dates.

### US5.2. Hotel options (MH)
As a traveller, I want hotel options for my destination, so that I can choose where to stay.

- AC5.2.1. Given a city and a minimum rating of 4 stars, When the plan is generated, Then the hotel section lists only hotels in that city rated 4 stars or higher, with their ratings.
- AC5.2.2. Given a city with no hotels at or above the minimum rating, When the plan is generated, Then the hotel section says none were found at that rating.

### US5.3. Attractions (MH)
As a traveller, I want nearby attractions listed, so that I can plan my days.

- AC5.3.1. Given a destination, When the plan is generated, Then it lists attractions near the destination.

### US5.4. Partial results when a source fails (MH)
As a traveller, I want to still get a plan when one information source is unavailable, so that a single failure does not block my planning.
Covers: FR5.4

- AC5.4.1. Given the weather source fails, When the plan is generated, Then the plan is returned and its weather section says it is unavailable, and the hotel and attraction sections are still filled.
- AC5.4.2. Given the hotel source fails, When the plan is generated, Then the plan is returned and its hotel section says it is unavailable, and the weather and attraction sections are still filled.
- AC5.4.3. Given the attraction source fails, When the plan is generated, Then the plan is returned and its attraction section says it is unavailable, and the weather and hotel sections are still filled.
- AC5.4.4. Given all three sources fail, When the plan is generated, Then the plan is still returned, with all three sections marked unavailable and the trip dates and destination filled.

## US6. Chat interface (feature area: chat UI)
Covers: FR6.1, FR6.2, FR6.3, FR6.4

### US6.1. Sign-in page (MH)
As a traveller, I want a sign-in page with username and password fields, so that I can get in.

- AC6.1.1. Given I open the app, When I am not signed in, Then I see the sign-in page.

### US6.2. Query page with plan display (MH)
As a traveller, I want to chat with the assistant and see the plan it produces, so that I can plan in one place.

- AC6.2.1. Given I send a request, When the plan is ready, Then it is shown on the query page.

### US6.3. Admin upload screen (MH)
As an administrator, I want an upload screen in the UI, so that I can load knowledge without a separate tool.

- AC6.3.1. Given I am an administrator, When I open the upload screen, Then I can load a document from it.
- AC6.3.2. Given I am a traveller, When I look for the upload screen, Then it is not shown.

## US7. Retention (feature area: retention)
Covers: FR7.1

### US7.1. Data deleted after 30 days (MH)
As a traveller, I want my plans and conversation history deleted after 30 days, so that old data does not pile up.

- AC7.1.1. Given a plan or conversation whose creation time is 30 or more whole days before the job's run time (UTC), When the daily retention job runs, Then no API returns it and it is removed from the database (hard delete; assumption A-4).
- AC7.1.2. Given a plan or conversation whose creation time is less than 30 whole days before the job's run time (UTC), When the daily retention job runs, Then it is still returned by the APIs and still stored.

## Assumptions

- A-4. Retention is a hard delete run daily (US7.1). Age is measured in whole 24-hour periods from creation time, in UTC. Confirm before Functional Design; this resolves OQ-1 in requirements.md for the stories.
- A-5. The password strength rule (US1.1, US1.4) is at least 12 characters, with at least one letter and at least one digit. Confirm before Functional Design.
- A-6. Sign-in tokens expire 60 minutes after they are issued, and signing out ends a token immediately (US1.2). Confirm before Functional Design.
- A-7. Refused requests return 401 when the caller is not signed in or the token is invalid or expired, and 403 when the caller is signed in but lacks the role or ownership.
