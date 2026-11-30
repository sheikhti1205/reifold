# ReiFold repository rules

ReiFold is a native Android personal workbench. `app/` is a browser prototype
kept as a behavior reference; `android/` is the product.

## Scope

- Follow `docs/PRODUCT.md` and `docs/ROADMAP.md`. They are the locked scope.
- Work one phase at a time and pass its gate before starting the next.
- Do not ask for routine implementation directives. Choose reversible
  defaults, record them in `DECISION_LOG.md`, and continue.
- Owner approval is required only for the production package identity, signing
  keys, production credentials, paid services, destructive data operations and
  public release. Continue independent work while waiting.

## Product

- Five top-level destinations: Home, Work, My Tasks, Inbox, You.
- The first complete release is the local-only Personal Workbench.
- List and Board ship first, both editable and independently configurable.
  Table, Grouped, Calendar, Cards and Timeline are designed for, not built.
- Team workspaces, AI, documents, whiteboards, integrations and web or desktop
  clients are later. Do not show controls for them.
- No placeholder modules, fake controls, fake sync or mock data presented as
  real. Every visible control performs a real action.

## Engineering

- Room is the local source of truth. The UI never touches a DAO directly.
- One canonical task model. Every view reads one repository; a change in one
  view appears in all others.
- ViewModel + `StateFlow` + unidirectional data flow.
- Saved views are configurations over canonical tasks, never a second copy of
  the data.
- User filter input is typed, validated and bounded. Never execute arbitrary
  SQL or expressions.
- Personal data stays on the device. Never ship a privileged key, never upload
  personal data, and never claim encryption that does not exist.
- No hidden data loss. Archiving, restore, backup and migrations need tests.
- Extend the existing Android project and CI workflow in place.
- Preserve `app/` and its Pages deployment.

## Visual

- Material Symbols Rounded for interface icons; no emoji, no mixed icon sets.
- Original ReiFold mark. Never trace a reference product, screenshot or logo.
- True-white Light, charcoal Dark, explicit pure-black AMOLED.
- Neutral cool default accent. Status, priority and danger use their own
  semantic colours.
- Thin separators, a small radius family, elevation only for overlays.
- 48dp touch targets for primary actions, AA contrast, system font scaling.
- Interface copy follows `docs/CONTENT.md`, and its checks must pass.

## Before a UI phase is complete

- No visible dead control and no horizontal overflow at 360dp.
- Empty, loading, error and recovery states are designed and tested.
- Phone, medium and expanded windows behave deliberately.
- Screenshots come from the running build, never a mockup.

## Records

- Update `PROGRESS.md`, `DECISION_LOG.md` and `CHANGELOG.md` as work lands.
- Tests accompany behaviour, not just compilation.
- Commit subjects describe the change.
