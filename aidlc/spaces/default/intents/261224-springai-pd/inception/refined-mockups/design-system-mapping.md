# Design System Mapping

> Stage: Refined Mockups
> Answer Q3 (B): use a component library. The exact library (Bootstrap or Material UI) is chosen in Build; this mapping is written so either works.

| Screen element | Component role | Bootstrap class or component | Material UI component |
|---|---|---|---|
| Sign-in form | Form with labelled inputs | `form`, `form-control`, `form-label` | `TextField`, `Button` |
| Sign-in error | Inline error | `alert alert-danger` | `Alert` severity error |
| Chat window | Scrollable message list | `card` with fixed-height list | `Paper` with `List` |
| Chat input | Multi-line input and send | `form-control` textarea, `btn` | `TextField` multiline, `Button` |
| Plan tabs | Tab navigation | `nav nav-tabs` with ARIA roles | `Tabs`, `Tab` |
| Loading state | Progress indicator | `spinner-border` | `CircularProgress`, `Skeleton` |
| Plan summary card | Summary block | `card` | `Card` |
| Saved plans list | Table or list | `table` or `list-group` | `Table` or `List` |
| Admin upload | File input | `form-control` type file | `Button` component="label" with hidden input |
| Top-k selector | Select | `form-select` | `Select` |
| Results list | Ordered list with scores | `list-group` | `List` with `ListItem` |
| Access-denied message | Page-level message | `alert alert-warning` | `Alert` severity warning |

## Tokens
- Colour: use the library's semantic colours (primary, danger, warning, success). Do not hard-code hex values in templates.
- Spacing: use the library's spacing scale.
- Type: body text at least 16 px; headings use the library's heading scale.

## Rules
- Any custom component must be built from these mappings; no new visual pattern without a note here.
- Contrast: all text and interactive states must meet WCAG 2.2 AA (see `accessibility-checklist.md`).
