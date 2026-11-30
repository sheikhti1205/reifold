# Architecture

## Shape

ReiFold is a client application. Personal data has no server dependency. The
Android app is a single-activity Kotlin application built with Jetpack Compose.
Room is the source of truth and DataStore holds small preferences.

```text
Compose UI
  ↓ state down, events up
Screen ViewModels (StateFlow<UiState>)
  ↓
Use cases and domain services (only where reusable or complex)
  ↓
Repositories (single access boundary)
  ↓
Room DAOs / DataStore / platform adapters
```

Rules that hold across every feature:

- The UI never touches a DAO, a database cursor or a preferences file directly.
- Repositories expose immutable domain streams. ViewModels map streams into
  screen state. Screens render state and send intents.
- Each user action runs as one transaction, so a task and its dependent rows
  (checklist items, tag links, custom values) cannot diverge.
- One task record backs every view. A change in a list, a board, a task detail
  sheet or Home updates all of them from the same stream. Views never keep
  copies of task fields.

## Data model

### Workspace

`id`, `kind` (`PERSONAL`; `TEAM` later), `name`, `createdAt`, `updatedAt`. The
personal workspace belongs to the local profile and needs no remote identity.

### Project

`id`, `workspaceId`, `name`, optional `description`, optional `folderId`,
presentation `colour`, `isStarred`, `sortKey`, timestamps, optional
`archivedAt`.

### Project status

`id`, `projectId`, `name`, `category` (`NOT_STARTED`, `ACTIVE`, `DONE`),
`sortOrder`, optional `colour`, optional WIP limit. The category decides
completion, not the label text. The default set is Backlog, To do, In progress,
Blocked, In review and Done, and every entry is editable.

### Task

Required: `id`, `workspaceId`, `projectId`, `title`, `statusId` (which must
belong to the same project), `priority` (`NONE`, `LOW`, `MEDIUM`, `HIGH`,
`URGENT`), `sortKey`, timestamps.

Optional: `description`, start, planned and due dates, due time and time zone,
`completedAt`, the status to restore on un-completion, `archivedAt`.

Related: checklist items, tag links, custom field values. Finishing a checklist
item never completes the task. Only the status category does.

### Dates

A date-only value is stored as an epoch day and rendered in the device date
format without time-zone conversion. A timed deadline also stores
minutes-from-midnight and a zone identifier. The two are separate types, not one
nullable timestamp.

### Activity

A change writes one row: the workspace, the kind of record and its id, the type of
change, the title or name the record had at the time, and when it happened. The
row is written in the same transaction as the change, so the record and its
history cannot diverge. The interface picks the verb when it draws the line, so a
task renamed or deleted later keeps the line it was recorded with, and a change of
wording needs no migration. Inbox reads these rows; it never rebuilds history from
current tasks.

### Saved views

A saved view stores a stable id and name, layout type, a typed filter, sort
rules, grouping, visible properties and their order, density and display
options, pinned and default state, a schema version, and its scope (private in
the first release). Saving, saving as new, resetting and discarding are separate
actions. Temporary filters do not overwrite a saved default until the user saves
them. Deleting a view never deletes tasks.

A project's default view is created the first time its screen opens, so a layout
always exists instead of being invented while drawing. The project screen changes
that view's layout between List and Board, and its filter over status, priority and
deadline is stored on the same view, so reopening the project draws the layout and
the conditions it was left with. The filter is typed and matched by one predicate
that both layouts read; unknown stored values are dropped rather than emptying the
view. Sorting, grouping and further saved views are not built yet, so no control
offers them.

### View engine

A view is a query plus a presentation definition over canonical tasks. The full
set is List, Board, Table, Grouped, Calendar, Cards and Timeline. The first
release registers and implements List and Board only. A view type appears in the
interface only when its renderer and tests exist.

Filters are validated typed conditions: each has a property, an operator that fits
that property, and a typed value. The built filter is a flat `ALL` of status,
priority and deadline conditions, with sets bounded by the project's statuses and
the five priorities. Grouped `ANY` trees, sorting and grouping are designed for but
not built. Filtering runs over the domain model so every renderer agrees on order
and counts.

## Storage and privacy

- Personal projects and tasks stay on the device. Nothing is uploaded.
- No account, no analytics SDK and no telemetry upload in the first release.
- Backup is a versioned file the user exports and restores. A restore validates
  the whole file and its schema version before replacing anything; a failed
  restore leaves the existing data untouched. If encryption is not implemented,
  the export is labelled unencrypted and carries an explicit privacy warning.
- Schema migrations are explicit and tested from every released version. There
  is no destructive fallback in production.

## Reliability requirements

- Every committed edit survives process death and relaunch.
- Reminders go through the platform scheduler and are cancelled when a task is
  completed, archived or deleted, or when its date changes.
- A corrupt or partly written file is reported, not silently replaced.
- Large workspaces stay responsive. The target is thousands of tasks without
  blocking the main thread, using paged queries and background mapping.

## Future team mode

Team collaboration is a separate phase with a separate backend project. The UI
keeps reading from the local repository; cloud access happens only behind a
repository data source and a sync service. Membership, roles and row-level
security are defined for that phase, not assumed by this one. Personal workspace
data never moves into a team workspace without an explicit user action.

## Browser prototype

`app/` is a standalone prototype of the workspace idea. It shares the product
concepts, not the storage model. Its JSON document is replaced by Room and typed
entities in the native app, and its optional cloud mode is outside the
personal-work release. The prototype is kept as a reference and demo.
