# Changelog

ReiFold is pre-release. This page records changes to the native application and
the browser prototype.

## Unreleased

### Android

- Five destinations with adaptive navigation: Home, Work, My Tasks, Inbox, You.
- Screen-specific layouts: overdue and today on Home, projects and archived on
  Work, the flat task list, the day's record in Inbox, appearance and about in
  You.
- Back returns to Home before it leaves the app, and each destination keeps its
  scroll position.
- Workspace bar with the mark, the workspace name and a statement that the data
  is on this device.
- Light, dark and AMOLED themes with four accents that persist across restarts.
- Design tokens for colour, type, shape and spacing, with contrast tests that
  fail the build below WCAG AA.
- Folded-tile mark, adaptive launcher icon and themed-icon layer.
- Emulator check for navigation, back behaviour and appearance persistence.

### Browser prototype

- Folded-tile mark in the header and as the tab icon.
- Plain wording for import, restore, backup and activity messages.
- Data summary names its contents instead of its record types.

### Repository

- Interface copy rules in `docs/CONTENT.md`, checked in CI.
- Design system documented in `docs/DESIGN.md`.
