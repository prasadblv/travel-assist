# Interaction Specification

> Stage: Refined Mockups
> Covers the four screens in `mockups.md`.

## Component-level behaviour

### Sign-in form
- Inputs: `username` (required), `password` (required, masked, with a show/hide toggle).
- States: idle, submitting (button disabled, spinner with text "Signing in"), error (message under the form), success (redirect).
- Keyboard: Tab order is username, password, show/hide, Sign in. Enter in the password field submits.
- Error message: "Username or password is not right." Never say which one is wrong.

### Chat input
- Multi-line text area; Enter sends, Shift+Enter adds a new line.
- While a request runs, Send is disabled and the chat shows "The assistant is planning your trip."
- A request that fails shows a retry button beside the message.

### Plan tabs
- Tabs follow the WAI-ARIA tabs pattern: arrow keys move between tabs, Home and End jump to the first and last.
- Each tab panel has five states: loading (skeleton), empty (the tab's own text from `mockups.md`), error ("This part could not load. Try again."), success, unavailable ("Unavailable right now").
- Hotels tab: no rating control here. The minimum rating shown above the hotel list is read-only and matches the value sent with the plan request.

### Minimum hotel rating control
- Select next to the chat message box, with values 1 to 5 stars and default 4.
- Changing it does not send a request; the value applies to the next plan request.
- Keyboard: reachable in the Tab order after the message box and before Send.

### Chat history
- "Chat history" opens the Conversation history list (Screen 5). Each entry shows its first message and date.
- Opening an entry loads its messages into the query page; a new message adds to that conversation only.
- The unavailable state shows the reason from the tool in plain words (for example "The weather service did not respond.").

### Saved plans list
- Sorted by creation date, newest first.
- Each row shows destination, dates, and status.
- Empty list: "You have no saved plans yet."
- Opening a plan shows Screen 3 (details). A plan the user does not own is not listed, so it cannot be opened.

### Knowledge base screen (administrators only)
- Shown only to administrators. Travellers get the standard "Page not found" page for its address.
- File input accepts the document types the loader supports; the rejected types are named in the error.
- Load button shows progress; success shows the document title and "Loaded."
- Replace (US4.3) opens a file picker for the same document; the list keeps the same row.
- Account screen (Screen 6): password form has inline errors that name the failing rule; Create account (administrators only) shows the duplicate field's name on refusal.
- Your plans (Screen 5): search runs on Enter or the Search button; the result count is announced politely.
- New conversation: clears the chat panel and starts a new conversation; earlier conversations stay in the chat history.
- Delete opens a confirmation dialog (see `mockups.md` Screen 4). Focus is trapped in the dialog and returns to the row's Delete button when it closes.
- Test query: Top k is a select with values 1 to 20, default 5.
- Results show rank, title, and score with two decimal places.

## Responsive behaviour
- Desktop (1200 px and wider): chat and plan side by side.
- Tablet (768 px to 1199 px): chat and plan side by side, with the chat narrower.
- Phone (under 768 px): chat above the plan. The plan tabs sit above the plan content and scroll sideways if they do not fit.

## Errors and messages
- Every error names what failed in plain words and gives one next step.
- No raw error codes or stack traces are shown to users.
- Refused access shows "You do not have access to this page." (403) or "Please sign in again." (401), matching the rules in the user stories.

## Focus and announcements
- After sign-in, focus moves to the chat input.
- When a plan finishes, a polite live region announces "Your plan is ready."
- Dialogs (the document delete confirmation only) trap focus and return it to the row's Delete button on close.
