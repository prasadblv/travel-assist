# Personas

## P1. Traveller
- **Role:** Individual planning a trip for themselves.
- **Goals:** Describe a trip in plain language and get a usable plan with weather, hotels, and attractions. Keep plans and come back to them.
- **Pain points:** Comparing many sites; plans scattered across tabs; out-of-date information.
- **Context:** Uses the web chat on a laptop or phone. Signed in with an account an administrator created.
- **Priority:** Primary.

## P2. Administrator
- **Role:** Maintains the travel knowledge base and user accounts.
- **Goals:** Load curated travel documents into the knowledge base, check that retrieval returns sensible matches, and create user accounts.
- **Pain points:** Knowledge that is not searchable; no way to tell whether a document is reaching the agent.
- **Context:** Uses the admin screens of the same web UI. Has the administrator role.
- **Priority:** Secondary; required for the knowledge base to be useful.

## Relationships
- The administrator creates the traveller's account (FR1.1).
- The traveller's plans are visible only to that traveller (FR4.1, FR4.3).
- The administrator's knowledge base feeds the traveller's plans (FR2.2).
