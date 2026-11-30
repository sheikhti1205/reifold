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
- Work lists the stored projects with their open task counts, creates a project
  in a dialog, and archives or restores one from its row. Opening a project shows
  its tasks, adds one, and completes or reopens it by tapping the row. Completing
  moves the task to the project's done status and reopening returns it to the
  status it came from. The emulator check creates a project, adds a task,
  completes it and archives the project before it tests back behaviour.
- Local store for the canonical task model: one workspace, projects with their
  own statuses, tasks, checklists, tags, custom fields, saved views, activity and
  reminders. Repositories are the only write path, and project creation writes
  its statuses in one transaction.
- Device tests for the storage rules: a personal workspace is created once,
  archiving is reversible, deleting a project takes its tasks with it, a task
  cannot borrow another project's status, a status holding tasks cannot be
  deleted, and a date-only deadline does not move.
- Android auto-backup is off, so the task database is not uploaded off the
  device by the platform.

### Browser prototype

- Folded-tile mark in the header and as the tab icon.
- Plain wording for import, restore, backup and activity messages.
- Data summary names its contents instead of its record types.

### Repository

- Interface copy rules in `docs/CONTENT.md`, checked in CI.
- Design system documented in `docs/DESIGN.md`.
