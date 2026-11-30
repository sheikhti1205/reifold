# Product

## What ReiFold is

ReiFold is a workspace for planning and finishing work. It gives you one place to
capture tasks, a way to shape statuses and properties to match each project, and
a view of what needs attention now.

## The core loop

Capture, organize, plan, execute, review.

1. **Capture.** Create a task from the main action, a project, a list row, a
   board column, or the Android share sheet. Quick capture asks for a title
   first and saves the task immediately. Everything else can be added later.
2. **Organize.** Put tasks in projects, define the statuses each project uses,
   and add tags and custom properties when they help.
3. **Plan.** Set due, start and planned dates, priority, and a reminder. A
   date-only deadline is not a time of day, and it must not move when the time
   zone changes.
4. **Execute.** Complete tasks, tick checklist items, move cards between
   columns, and record what changed.
5. **Review.** See progress per project, what slipped, and what needs a
   follow-up. Progress comes from the task records, not from the screen that
   happens to show them.

## Who it is for

People who manage their own work and small projects: freelancers, students,
makers, and individuals inside larger organizations who want structure without a
team platform. The first release is a personal tool. Team collaboration comes
later.

## The five destinations

| Destination | Purpose |
| --- | --- |
| **Home** | What needs attention now: My Day, overdue and upcoming work, progress, recent projects. |
| **Work** | The workspace and project directory, and each project's own environment. |
| **My Tasks** | Every personal task across projects, with filters and saved views. |
| **Inbox** | Local activity: completions, moves, reminders and system events. |
| **You** | Local profile, appearance, preferences, data, backup and restore, help. |

Phone layouts use bottom navigation. Wider windows use a navigation rail or a
multi-pane layout. Adding a sixth destination needs a product decision of its
own.

## What the first release includes

- A personal workspace that needs no account and works offline.
- Projects with names, descriptions, colour, folders, starring, archive and
  restore.
- Project statuses with semantic categories (not started, active, done) so
  progress does not depend on the label text. Statuses can be renamed,
  recoloured and reordered.
- Tasks with title, description, status, priority, start, planned and due dates,
  checklists, tags and custom values.
- Seven custom property types: text, number, date, single select, multi-select,
  checkbox and URL.
- List and Board views over the same tasks, with filtering, sorting, grouping,
  property visibility, density, and saved views that can be saved, saved as new,
  reset or discarded.
- My Day, My Tasks, per-project views, a Home summary and a local activity Inbox.
- Quick capture, including the Android share sheet for text and links.
- Local reminders and local search.
- Appearance: true-white light theme, dark theme, an explicit AMOLED option,
  density, and a restrained neutral default accent with a small set of
  alternatives.
- Versioned backup export and restore. A restore validates the file before it
  replaces any data.

## What the first release leaves out

Team workspaces, sharing, membership and roles. Accounts and cloud sync, since
the personal workspace needs no sign-in. Comments, chat and mention feeds.
Documents, wikis and whiteboards. AI features. Web and desktop clients. Table,
grouped, calendar, cards and timeline views.

A feature on this list has no control in the interface.

## Principles

**Detail without clutter.** A screen should hold real project detail and still
scan quickly. Hierarchy does the work that decoration would otherwise fake.

**Explicit configuration.** Views, properties and statuses are objects the user
can name, edit and delete, not hidden defaults.

**Honest empty screens.** An empty screen says what it is for and what to do
next. Sample data never stands in for the user's own.

**One task everywhere.** A task edited on one screen updates on every other. The
same control means the same thing throughout the app.

**Accessible by default.** Contrast that meets WCAG AA, touch targets that meet
platform guidance, text that survives large font scales, and no meaning carried
by colour alone.

**Local by default.** Personal work stays on the device until the user exports
it.
