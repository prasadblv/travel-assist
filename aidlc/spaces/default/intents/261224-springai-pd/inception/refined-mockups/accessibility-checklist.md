# Accessibility Checklist (WCAG 2.2 level AA)

> Stage: Refined Mockups
> Target from Q1 answer A: WCAG 2.2 level AA. Each item is checked during Build and at the Build and Test stage.

## Perceivable
- [ ] 1.1.1 Non-text content: every icon and image has a text alternative (or is marked decorative).
- [ ] 1.3.1 Info and relationships: forms use real labels; headings follow order (one h1 per page).
- [ ] 1.3.5 Identify input purpose: username, password, and email fields have autocomplete values.
- [ ] 1.4.3 Contrast (minimum): text 4.5:1, large text 3:1, checked against the library's theme.
- [ ] 1.4.4 Resize text: layout still works at 200% zoom.
- [ ] 1.4.10 Reflow: plan and chat remain usable at 320 px width without horizontal scrolling (tabs excepted).
- [ ] 1.4.11 Non-text contrast: focus rings and form borders meet 3:1.
- [ ] 1.4.1 Use of colour: errors, required fields, and plan status use text or an icon as well as colour.
- [ ] 1.4.12 Text spacing: content stays readable when line height, paragraph spacing, letter spacing, and word spacing are increased.

## Operable
- [ ] 2.1.1 Keyboard: every control works without a mouse, including the plan tabs.
- [ ] 2.4.3 Focus order: follows the visual order on every screen.
- [ ] 2.4.7 Focus visible: a visible focus ring on every control.
- [ ] 2.4.2 Page titled: every page has a title that names the screen (for example "Sign in - Travel Assistant").
- [ ] 2.4.11 Focus not obscured: sticky headers never hide the focused control.
- [ ] 2.2.2 Pause, stop, hide: the plan-in-progress status does not move or update on its own in a way that cannot be paused; any auto-refresh has a stop control.
- [ ] 2.5.8 Target size: interactive targets at least 24 by 24 CSS px.

## Understandable
- [ ] 3.2.2 On input: no form submits on field change without a clear button.
- [ ] 3.3.1 Error identification: each error names the field and the problem.
- [ ] 3.3.2 Labels or instructions: every required field is marked.
- [ ] 3.3.3 Error suggestion: each error says how to fix it, for example "Password must be at least 12 characters."
- [ ] 3.3.7 Redundant entry: the sign-in and admin forms do not ask for the same data twice.
- [ ] 3.3.8 Accessible authentication: sign-in does not need a memory test; password fields accept paste and password managers.
- [ ] 3.1.1 Language of page: the page language is set to English (`lang="en"`).
- [ ] 3.2.3 Consistent navigation: header links appear in the same order on every page.
- [ ] 3.2.4 Consistent identification: the same action (for example Delete) uses the same label everywhere.

## Robust
- [ ] 4.1.2 Name, role, value: custom plan tabs use the WAI-ARIA tabs pattern.
- [ ] 4.1.3 Status messages: "Your plan is ready" and error messages use a polite live region.

## Screen-specific checks
- Sign-in: error announced; focus moves to the first invalid field.
- Query page: chat messages announced politely; plan completion announced once.
- Admin upload: file input is reachable by keyboard; upload progress is announced.
- Access-denied: page title and heading say what happened.
