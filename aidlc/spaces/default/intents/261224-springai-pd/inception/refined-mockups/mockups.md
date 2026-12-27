# Refined Mockups: Spring AI Travel Assistant

> Stage: Refined Mockups
> Sources: `user-stories/stories.md`, `requirements-analysis/requirements.md`, `practices-discovery/team-practices.md`
> Answers used: Q1 WCAG 2.2 AA, Q2 desktop, tablet, and phone, Q3 a component library (Bootstrap or Material UI, to be chosen in Build), Q4 tabs for the plan.

Four screens are needed. Each one maps to user stories. The layouts are described as wireframe-level text; visual styling is left to the design system.

---

## Screen 1: Sign-in (US1.2, US6.1)

```
+-----------------------------------------+
|  Travel Assistant                       |
|                                         |
|  Username  [______________________]     |
|  Password  [______________________]     |
|                                         |
|  [ Sign in ]                            |
|                                         |
|  Error line (hidden until needed)       |
+-----------------------------------------+
```

- Username and password fields are labelled, not placeholder-only.
- Error text appears under the form and is announced to screen readers.
- After a successful sign-in, the user lands on Screen 2.
- Empty submit is refused with a message on the field that is empty.

## Screen 2: Query page with travel plan (US2.1, US2.2, US3.1, US6.2)

```
+--------------------------------------------------------------+
|  Travel Assistant   [Your plans] [Knowledge base]* [Account] |
+--------------------------------------------------------------+
|  Chat                         |  Your plan                   |
|  [ New conversation ] [ Chat history ]                       |
|  ---------------------------  |  Paris, 12-14 May            |
|  You: Plan 3 days in Paris    |  Summary: 3 days             |
|       in May                  |  ---------------------------  |
|  Agent: Here is a plan.       |  [Days] [Weather]            |
|  (If the destination is       |  [Hotels] [Attractions]      |
|   missing: "Which city?")     |  ---------------------------  |
|  Minimum hotel rating [4 v]   |  ...                         |
|  [ Type a message     ]       |                              |
|  [ Send ]                     |                              |
+--------------------------------------------------------------+
* Knowledge base link is visible to administrators only (US6.3).
```

- On a phone, the chat and the plan appear one above the other, and the plan tabs stay at the top of the plan area.
- The summary sits above the tabs. The tabs are Days, Weather, Hotels, Attractions (Q4 answer B).
- A request with no destination gets the reply "Which city would you like to plan for?" and no plan is created (AC2.1.2).
- "New conversation" starts an empty chat and leaves earlier conversations saved in the chat history (AC2.3.2).
- "Chat history" opens Screen 5 at its Conversation history section, which lists each earlier conversation by its first message and date. Opening one shows its messages on the query page; a new message continues that conversation only. This is the history use described in US2.3 (AC2.3.2), and the 30-day removal in US7.1.
- "Your plans" opens Screen 5; "Account" opens Screen 6 for the signed-in user.
- Each tab shows its own state: loading, empty, error, success, or unavailable (US5.4). An unavailable section shows the text "Unavailable right now" with the reason in plain words.
- The minimum hotel rating is a control next to the message box, with choices 1 to 5 stars and default 4. It is the input for the rating filter in AC5.2.1: the value is sent with the plan request, before the plan is made. It is not changed on the plan afterwards. The 1-to-5 range and default 4 are design choices; the stories give 4 stars as the example, so the human should confirm them. When no hotel meets the rating, the Hotels tab says "No hotels in [city] rated [N] stars or higher." (AC5.2.2).
- Each tab has its own empty text: Days "No days planned yet."; Weather "No forecast for these dates."; Hotels as above; Attractions "No attractions found near [destination]." Before any plan exists, the summary reads "No plan yet. Describe a trip to start."
- Saved plans are listed under the "Your plans" link (US3.2, US3.3, US3.4). The list shows only the signed-in user's plans.

## Screen 3: Plan details (US3.1, US3.3, US3.4)

```
+--------------------------------------------------------------+
|  Plan: Paris, 12-14 May                    Status: planned   |
|  Summary: destination, dates, number of days                  |
|  [Days] [Weather] [Hotels] [Attractions]                     |
|  ---------------------------------------------------------   |
|  Selected tab only, for example Hotels:                       |
|  Minimum hotel rating: 4 stars (read-only)                    |
|  Hotel list with ratings                                      |
|  ---------------------------------------------------------   |
|  Travel window: 12-14 May                                     |
|  Available dates: 12 May, 13 May, 14 May                      |
|  Availability: ...  (or "none found")                         |
|  Reviews: ...       (or "none found")                         |
+--------------------------------------------------------------+
```

- Only one tab panel is shown at a time; the others appear when their tab is selected (Q4 answer B). The example above shows the Hotels tab selected.

- The full plan contents appear, the same as on Screen 2, with the availability and reviews block below the tabs (AC3.1.1, AC3.4.1).
- Status uses the three defined values: draft, planned, cancelled.
- A missing value shows the explicit text "none found".
- Access to another user's plan shows the refusal page below, not the plan (AC3.1.2, AC3.4.2). The page does not reveal the plan's destination or dates.

```
+--------------------------------------------------+
|  You do not have access to this plan.            |
|  [ Back to your plans ]                          |
+--------------------------------------------------+
```

## Screen 4: Knowledge base (US4.1, US4.2, US4.3, US6.3)

Administrators only. The link is named "Knowledge base" everywhere (header link, page title, and this screen). Travellers never see this screen or its link (AC6.3.2). A traveller who types the address directly gets the standard "Page not found" page, which does not reveal that the page exists.

```
+--------------------------------------------------------------+
|  Knowledge base                                              |
|                                                              |
|  Load a document                                             |
|  Title [________________]   Author [__________] (optional)   |
|  Source type [Text v] (optional)                             |
|  File [Choose file]                                          |
|  [ Load document ]                                           |
|                                                              |
|  Documents                                                   |
|  Title              Loaded           [Replace] [Delete]      |
|  Paris guide        12 May 2026      [Replace] [Delete]      |
|                                                              |
|  Test query  [__________]  Top k [5 v]  [ Run ]              |
|  1. Document title   score 0.91                              |
+--------------------------------------------------------------+
```

- Load: a file and a title are required; author and source type are optional metadata (US4.1). Only file upload is offered.
- Documents list: each row has Replace (update, US4.3) and Delete (US4.3).
- Delete asks for confirmation in a dialog: "Delete this document? It will no longer appear in test results." The dialog has Delete and Cancel buttons and returns focus to the Delete button in the row when closed.
- Test query: Top k is a choice from 1 to 20, default 5 (AC4.2.1). Results show the score next to each match, highest first.
- Refusals: a traveller who calls the API gets 403 with "You do not have access to this page." (AC4.1.2, AC4.2.2).

---

## Screen 5: Your plans (US3.2, US3.3)

```
+--------------------------------------------------------------+
|  Your plans                                                  |
|  Search [destination or constraint______] [ Search ]         |
|                                                              |
|  Destination   Dates        Status    Created                |
|  Paris         12-14 May    planned   3 Dec 2026   [Open]    |
|  Rome          2-5 June     draft     1 Dec 2026    [Open]   |
|                                                              |
|  No match: "No plans match that search."                     |
|  Empty list: "You have no saved plans yet."                  |
+--------------------------------------------------------------+
```

- Search matches destination or constraint text in the signed-in user's own plans only (AC3.2.1, AC3.2.2).
- Opening a row shows Screen 3. Plans of other users are not listed.

```
+--------------------------------------------------------------+
|  Conversation history                                        |
|  "Plan 3 days in Paris"        11 Dec 2026     [Open]        |
|  "Weekend in Rome"             2 Dec 2026      [Open]        |
|  Empty: "You have no earlier conversations."                 |
+--------------------------------------------------------------+
```

- Conversations are listed for the signed-in user only (US2.3). Each is removed by the 30-day retention job (US7.1).

## Screen 6: Account (US1.4, US1.1)

```
+--------------------------------------------------+
|  Account                                         |
|  Change password                                 |
|  Current password [__________]                   |
|  New password     [__________]  (12+ characters, |
|                                  letter and digit)|
|  Confirm new password [__________]               |
|  [ Save password ]                               |
+--------------------------------------------------+
```

- Saving with a wrong current password or a new password that fails the rule is refused, with the reason named next to the field (AC1.4.2, AC1.4.3).
- Administrators also see a "Create account" section on this screen: username, email, initial password, and "Create account". Duplicate username or email is refused with the field named (AC1.1.4). Travellers do not see this section (AC1.1.2).

## Navigation

- Sign-in → Query page after sign-in.
- Query page → Plan details (Screen 3), Your plans (Screen 5), and Chat history (Screen 5, Conversation history section).
- Administrators see one extra header link: Knowledge base. Travellers do not see this link.
- Account (Screen 6) is reachable from the header for every signed-in user.
- Sign out is a header action. It takes effect at once, with no dialog, returns to the sign-in page, and ends the token (AC1.2.4).
