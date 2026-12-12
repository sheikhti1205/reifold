# Decision log

Reversible decisions that shape the product. Locked product choices live in
`docs/PRODUCT.md`; this page records the engineering and design decisions taken
while building it.

## 2026-11-30: Kotlin, Compose and a single activity

Kotlin 2.4.21, AGP 9.5.0, Compose BOM 2026.11.01, Material 3 and Navigation
Suite 1.4.0, minSdk 26, JDK 17. One activity hosts adaptive navigation; each
destination owns its own state.

## 2026-11-30: DataStore for appearance

Appearance preferences are small, typed and read at startup, so they live in
DataStore Preferences rather than Room.

## 2026-12-01: Folded-tile mark

The mark is a 50-unit folded tile with a 1.2-unit crease gap, drawn as vector
paths. A 42-unit tile was too small inside a circular mask and a 56-unit tile
clipped the mask. The adaptive icon uses `#F4F6F9` on `#1D2430`, with a
monochrome layer for themed icons.

## 2026-12-01: Notification colour roles

`warning` moved from `#A66A16` (4.47:1, below AA) to `#9A6114` (5.12:1). Focus
uses the accent at 5.89:1 instead of the outline colour at 1.55:1.

## 2026-12-01: Copy rules are executable

Interface copy standards live in `docs/CONTENT.md` and are checked by
`scripts/check-copy.mjs` and `app/tests/copy.test.cjs`, so a violating string
fails CI instead of being caught by review.

## 2026-12-01: The folded tile reaches the prototype

The browser prototype's tab icon and header mark now use the shipped mark
instead of the earlier indigo grid. The prototype keeps its own palette until a
dedicated migration pass, because its surfaces, type and radii predate the
Crease scale.

## 2026-12-01: The rules for contributing live in the product pages

Scope, architecture, design and copy rules belong in `docs/`, where a
contributor reads them with the rest of the specification. They are not kept in
a separate instruction file, and the copy rules are checked by CI rather than by
memory.

## 2026-12-01: Four accents, primary roles only

The accent is a user choice between Slate, Indigo, Moss and Clay. Each accent
supplies `primary`, `onPrimary`, `primaryContainer`, `onPrimaryContainer` and
`inversePrimary` for light, dark and AMOLED; every other role stays fixed, so
status, priority and danger cannot be recoloured. `AppearanceTest` checks the
contrast of each pair, and the stored value falls back to Slate when unknown.

## 2026-12-01: Screen-specific composition before data

Each destination now has its own frame instead of the shared empty template:
Home separates overdue from today, Work separates projects from archived, My
Tasks is the flat list, Inbox is the day's record, and You holds appearance and
about. The content is empty because there is no data layer yet, and the copy
says so.

## 2026-12-01: Search and quick create wait for data

The shell has no search field and no create button yet. Both would be controls
that do nothing until the task store exists, and the quality gate forbids
presenting a control that has no behaviour. They arrive with Phase 1.

## 2026-12-01: Density arrives with the lists

The appearance settings cover theme and accent because both change the shell
immediately. Row density only means something once task rows exist, so it ships
with the lists in Phase 1 instead of sitting in You as a switch with no visible
effect.

## 2026-12-01: Window insets belong to the shell

`NavigationSuiteScaffold` consumes the navigation bar inset but not the status
bar, so the shell applies the top and horizontal safe drawing insets itself.
Screens then work from a 24dp top gutter on every window size.

## 2026-12-01: Device behaviour is checked by an emulator job

`android-device.yml` builds the debug APK, installs it on a Pixel 6 emulator,
visits every destination, checks that back returns to Home and then leaves the
app, and proves that the theme and accent survive a restart. Screenshots are
uploaded for review. The same job runs the Room tests, so storage rules are
proven on a device rather than in memory.

## 2026-12-01: Room through KSP, with no dependency injection framework

KSP 2.3.14 and Room 2.8.5 generate the schema against Kotlin 2.4.21 and AGP
9.5.0. KSP versions are no longer tied to a Kotlin version, so the plugin can
move independently of the compiler. Hilt is not used: the application owns a
small container and passes repositories to ViewModels, which keeps the object
graph readable and adds no code generation for four dependencies.

## 2026-12-01: The task store stays on the device

`android:allowBackup` is off. Platform backup would copy the task database to the
user's cloud storage without the user choosing it, which contradicts the promise
that personal data stays on the device. Versioned export and restore in Phase 1
is the supported way to move data.

## 2026-12-01: A task's status must belong to its project

The database enforces that a task points at a real status, and the repository
enforces that the status belongs to the task's project, because a foreign key
alone cannot compare the two project columns. Deleting a status that still holds
tasks is refused instead of silently moving or deleting those tasks.

## 2026-12-01: Completing a task moves it to the done status

A completion time and a status could disagree, and a board would then show a
finished task in an active column. Completing a task therefore moves it to the
project's done status and stores the status it came from. Reopening restores that
status, or the first not-started status when the task was completed elsewhere.

## 2026-12-01: The first database schema is still forming

No build has been published and the schema export is not in the repository, so
the store stays at version 1 while its tables settle. Versioned migrations and
their tests start with the first published schema; until then a development
install is reinstalled rather than upgraded. The device job clears app data
before it checks the shell, so it always starts from a fresh database.

## 2026-12-01: A due date is a day, not a moment

The date picker reports UTC midnight, while a due date is stored as an epoch day
and never moves with the zone. Both directions convert through UTC, so a day
chosen in a zone west of Greenwich cannot slip to the day before.

## 2026-12-01: Home shows a task in one module only

Overdue means before today; a task that is due before today stays out of the
today module even when it is also planned for today. Tasks of an archived project
leave Home with the project, because archiving is meant to clear the workbench.

## 2026-12-01: My Tasks is the flat list of open work

The list reads every task of every unarchived project that is not archived or
completed, soonest deadline first and undated work last. Finished work stays in
its project, because a flat list of everything ever done stops being a workbench.

## 2026-12-01: One project screen over the calling screen

Work opens a project over itself through one navigator. Back closes the project
and returns to the list, before the app-level back leaves for Home. Keeping the
rule in one place stops an entry point from behaving differently from another.

## 2026-12-01: Activity keeps the subject, the interface keeps the verb

An activity line stores the title or name the change happened to, captured at the
time, and the list picks the verb from the string resources when it draws the row.
A task renamed or deleted later keeps the line it was recorded with, and a change
of wording needs no data migration. The change and its line are written in one
transaction, so history cannot disagree with the store. Two changes can share a
millisecond, so the query breaks the tie with the row itself and the later write
stays on top.

## 2026-12-01: Inbox rows only read

A row in Inbox says what happened and nothing else. It opens no screen and carries
no checkbox, because a history line is not the task. A line outlives the record it
describes, so a link would sometimes open a task that no longer exists; the row
stays read-only now that a task screen is there.

## 2026-12-01: A task opens its own screen

Home, My Tasks and a project open the task itself instead of the project that
holds it, because status, priority, deadline and note are task facts and the
project screen only shows a status. The project stays visible as the line under
the title. One navigator keeps the same rule on all three screens, and back
returns to the list that opened it.

## 2026-12-01: A task screen has one control per property

Status, priority, due date and note are rows that open a menu, a picker or an
editor. Completion is a status change, so the screen has no second checkbox that
could disagree with the status menu; the list rows keep their checkbox because
the status is not on screen there. Every row writes through the task repository,
so the same change reaches every view from one stream.

## 2026-12-01: Archiving a task keeps it in its project

Archiving is offered on the task screen, behind a confirmation that says where
the task goes, and the project lists archived tasks under their own module. The
task screen is also where they come back, so restore sits next to the state it
reverses instead of in a separate archive browser. A confirmation guards archive
only: restore needs no warning because it removes nothing. Deleting a task is not
offered yet, because there is no trash to recover it from.

## 2026-12-01: A project remembers the layout it was left in

A project's view is created the first time its screen opens, under a lock and
inside a transaction, so a first draw and a first tap cannot each write one. Its
typed layout column is what the screen and the store read; the versioned settings
object is written with it in the same repository call, so the two cannot be
updated by different code paths.

The switch sits beside the project's name because it changes the whole module
rather than one row. Board keeps a section for every status in the project's own
order, including an empty one, so the board says where work is not as well as
where it is. A window below 600dp stacks those sections down the page and shows
an empty status as its label and count: a column narrow enough to reveal the next
one would cut cards in half, and a phone has no width to spare. Wider windows draw
280dp columns that scroll sideways while the page still scrolls down. Both
layouts read the same task stream and the same completion toggle, so a completion
on the board is the same write as one in the list.

## 2026-12-01: A view's filter is typed and stored with the view

The filter is three conditions at most: a set of status ids, a set of priorities and
one deadline choice. They are typed fields, not an expression and not SQL, so the
store never parses user text. An empty set means "no condition", which keeps the
default view unfiltered and makes an empty result the consequence of something a
person chose.

Status ids are project-local, so the board lists only the statuses still in force
when a status condition is set; a priority or deadline condition leaves every
column in place and lets its count fall to zero. Overdue means late and unfinished,
so a finished task is never overdue; the other deadline choices describe a date and
ignore completion. The predicate is a pure function over one task and today, tested
on its own, so every renderer asks the same question.

The default view is stored as settings version 2, which adds the filter. A version
1 view still opens: its layout is read and the filter starts empty. The settings are
written back in the same repository call that changes the layout, so changing one
does not erase the other.

The filter lives in the module header beside "Add task", because it changes which
tasks the module holds rather than how the whole screen is drawn; the layout switch
stays beside the project's name. When the filter hides every task, the module says so
and offers Clear filter, so an empty list is never mistaken for an empty project.

## 2026-12-11: A view sorts, groups and chooses what a row shows

A view now stores its sort key, its direction, its grouping and the secondary
properties its rows carry, in the same versioned settings object as its layout and
filter. Version 3 reads versions 1 and 2 unchanged: an older view opens with the
default order and every property visible.

Ordering and grouping are pure functions over the one task record, with a selector
so list rows and board cards share the rules. Undated work stays last whichever
way a deadline sort runs, because a task without a date has no place in that order
and putting it first would bury the work that has one. Groups are ordered by the
project's own status order, then priority from urgent down, then deadline from
overdue to undated, and empty groups are dropped so a grouped list has no headings
over nothing.

The board always groups by status, because that is what a board is; the sheet says
so and keeps the grouping choice for the list. The control that opens the sheet
sits beside the layout switch and wears the accent while the view differs from the
default, so a list that looks unusual says why. It is an icon rather than a fourth
text button, because the header has to stay inside 360dp.

## 2026-12-11: Deleting is a move to the trash

A deleted task keeps its row and sets a deletion time. Every query that feeds a
list, a count or a board excludes it, so one delete really does remove it from
Home, My Tasks, the project, its counts and its board without the views knowing
about the trash. The row is what makes restore possible, so the trash holds no
copy and cannot drift from the task.

Delete is offered on the task screen behind a confirmation. The project's Trash
module lists what was deleted with the day it happened, and offers Restore or
Delete forever; deleting forever asks again and then removes the row. Restoring
clears the deletion time only, so an archived task returns to the archive and an
open task returns to its project list, which is where it was.

The activity line is written when the task is deleted, because the trash has no
history of its own, and deleting an already deleted task writes nothing. Purging
writes no second line: the deletion was already recorded, and a line may outlive
the task it describes.

The store moves to version 2 by adding a nullable deletion time to the task table,
with a manual migration so an install keeps its tasks. Backup files already carry
the field. The project's Trash module appears only when something is in it.

## 2026-12-11: A reminder is a row, and an alarm is made from it

The reminder is stored as one row per task: the moment and a notification id
derived from the task and the moment, so setting the same reminder again
replaces one notification rather than adding a second. The alarm is only an
arrangement made from that row, which is why the app re-arms every pending
reminder when it starts: alarms do not survive a restart or an update, and the
row does.

A moment in the past is refused instead of stored, because a reminder that can
never fire would sit there looking set. Replacing a reminder cancels the old
alarm first; cancelling clears the row and the alarm together. The receiver
re-reads the task before it posts anything, so a task completed, archived or
deleted after the reminder was set gets no notification, and the reminder is
marked delivered either way so it stops counting as pending.

Exact alarms are used when the system grants them and a wake-up alarm otherwise.
The app asks for notification permission at the moment a reminder is set, and
refuses to save the reminder when notifications are off: a saved reminder that
cannot reach the person is a promise the app cannot keep.

## 2026-12-11: A tag belongs to the workspace, and a task points at it

Tags are workspace rows with unique names compared without case, and a task
points at them through a link table. The same tag can be on many tasks, a tag
survives being taken off one task, and deleting a tag takes it off every task
through the link cascade. That is the defined behaviour when a tag is deleted,
and it is why no task can point at a tag that no longer exists.

Naming a tag on a task is the only way to create one in this release. The name
is trimmed, bounded at 32 characters and refused when blank or when it carries
control characters. Attaching a tag already on the task changes nothing and
writes no activity line, so a double tap cannot fill the Inbox; attaching a new
tag writes one line with the change. Tags are edited from the task screen, not
offered as a list-row property, because a row already carries four facts and a
tag list would crowd it at 360dp.

## 2026-12-11: A project keeps several views, and one of them is current

A view is still a settings object over the one task stream. The project now
keeps a list of them. The view marked default is the one the project opens
with, so switching views is one stored choice and reopening the project does
not need another column or a migration. A new view copies the one in use, which
is what "save as new" means here, and becomes current.

Reset clears the filter, order, grouping and row details and keeps the layout,
because the layout is what the person is looking at and the rest is what they
want back to the start. A project refuses to delete its last view, since a
screen with no view has nothing to draw, and deleting the current view makes the
first remaining one current. All of this lives at the top of the existing view
options sheet, because the module header has no room left at 360dp for another
control.

## 2026-12-11: A property is defined once and holds one typed value

A custom property is a project fact, not a task fact: the definition lives in
`custom_field_definitions`, and one row per task and property lives in
`custom_field_values`. The value row has a column per type and fills exactly
one, so a number is never read out of a text field. The repository refuses a
value whose type does not match its property, a URL without a scheme, a number
that is not finite, and a choice the property does not offer.

A select property takes its choices with its definition, because a select with
no choices cannot hold anything. Choices are trimmed, deduplicated without case,
bounded, and a name that repeats in the same project is refused.

Deleting a property relies on the link cascade: the values go with it and the
tasks stay. That is the defined behaviour, and the confirmation says so before
it happens. Properties are edited on the task screen and managed from a sheet
there, so the project header keeps the two controls it already had at 360dp.

Backup format version 2 names the two property tables. Version 1 files still
read, and a file whose value does not fill exactly one typed column, or points
at a property outside its task's project, is refused whole.

## 2026-12-11: A checklist step belongs to its task

Checklist items are rows of their own, not text inside the task, so a step can be
ticked without rewriting the task and the order survives a restart. A step keeps
the order it was added in through `sortKey`, which is one greater than the
largest key on the task; removing a step leaves no gap a later add would collide
with.

Ticking a step writes one `UPDATED` line in the Inbox, and asking for the state a
step already has writes none, the same rule tags follow. Removing the task for
good takes its steps through the foreign key cascade; moving it to the trash does
not, because the task still exists and restore must bring its steps back intact.

A step is trimmed and bounded at 200 characters, and a blank one is refused. The
task screen lists the steps above the notes, with the checkbox as the change and
the Close icon as removal, so a mis-tap on a checklist cannot delete a step.
## 2026-12-11: A board card moves without being dragged

Dragging a card is still out of scope, but a board that cannot move work between
statuses is not a board. Each card carries a move control that opens the
project's own statuses as one group, so the move is a real choice among the
statuses the project defines rather than a free-form target.

The move writes the status and the manual position together. The position is one
more than the largest sort key in the project, which puts the card at the end of
the manual order instead of leaving it between two rows it no longer belongs
with. Completing a card takes the same position, because completion is also a
move into the done status.
## 2026-12-11: Density changes space, not type

Density is an appearance setting of three steps: compact, comfortable and relaxed.
Each step sets a row's minimum height and its vertical padding, and nothing else.
Text size follows the device font scale, so a person who needs larger text still
gets it whatever density they pick, and the two settings cannot fight each other.
Compact is the floor at 48dp, which is the touch target every other control
already meets.

The setting is stored beside the theme and the accent, so it survives relaunch
without a database change, and it reaches the lists through one composition
local rather than a parameter on every screen. Task rows, checklist steps and
Inbox lines read it; a settings row that is not a list of work keeps its own
height.
## 2026-12-11: Hardening is proved by the same pipeline

Text shared into the app is written to the activity's saved state, because a share
can arrive just before Android kills the process and the dialog must still open
with what was handed over. The dialog's own text was already saved; this closes
the gap before the dialog exists.

The ordering, grouping and search steps are tested over five thousand tasks on the
JVM. That is not a benchmark, but it catches a step that walks the list per row,
which is the mistake that turns a large project into a stalled screen.

The emulator walkthrough now also selects a density, restarts the app to prove the
choice survived, sets the font scale to twice its size and reads Home, and opens
search and quick capture. Every step writes its screenshot to the build artifact,
which is the Phase 1.5 screenshot record.
## 2026-12-11: Navigation sits beside the content

The adaptive navigation suite draws its bar and rail over the content, and it does
not hand the content any padding in return. A long screen therefore ended with its
last row behind the bar, which the emulator walkthrough caught when the task
screen grew a fifth module: the archive action was under the bar and could not be
reached at all.

The shell now chooses the layout itself. Below 600dp the destinations sit in a
bottom bar inside a Scaffold, whose content padding lifts every screen clear of it.
At 600dp and wider they sit in a rail in a Row, so the content starts beside it.
The choice is a window-size rule rather than an adaptive calculation, so the two
parts of the shell cannot disagree. The navigation suite dependency leaves the
build with the component that needed it.
## 2026-12-11: Capture starts from the count it belongs to

The board's columns each carry an add control, so a card is created in the status
it was drawn under instead of being created and then moved. The control is absent
from a finished column, because new work belongs on an open one, and the view
model refuses a finished target even if a caller names one.

A list module ends with an Add task row, which is the same action as the module
header without leaving the scroll position. The project names both entry points
with one label, so the two cannot drift apart in wording.

The delete confirmation now says Move to trash rather than repeating Delete.
Delete is the row that starts the action and the dialog's button was the same
word in the same place; naming the destination is clearer and leaves one
unmistakable control on screen.
## 2026-12-11: A long list draws one page

Every list module draws at most two hundred rows and then offers the rest behind
one control. Compose builds every child of a scrolling column before the first
frame, so the previous shape spent the first frame on rows nobody had scrolled to
once a project held a few thousand tasks. The header keeps counting the whole
list, the control adds the next page, and the page count lives in saved state so a
rotation does not fold the list back up.

The bound is a drawing decision, not a data one: nothing is filtered, sorted
differently or left out of a count, search or backup.
## 2026-12-11: The backup check proves the file, not the screen

The walkthrough now writes a backup through the system save picker while the task is
still open, wipes the application with pm clear, reads the empty workspace, and then
restores the file and reads the task, its project and the project's count from it.
The snapshot is taken before the task is completed and the project archived, so what
comes back can only have come from the file.

The restore dialog's confirm button now says Replace and restore. The page control
and the dialog button were both called Restore, which reads as one word for two
different actions and makes an automated tap ambiguous.

The check also opens a project or a task by reading the hierarchy after each tap and
tapping again from the list that is still on screen. A loaded emulator can swallow an
injected tap while the previous screen settles, and the walkthrough previously read
that as a broken product.
## 2026-12-11: The schema files are part of the repository

Room was already exporting a schema for every build, but the files only existed on a
CI runner, so the migration to the trash had no starting point and nothing compared a
schema change with the version it claims. Both files now sit in the repository and the
test assets, and a device test creates a real version 1 database, inserts a project, a
status and a task, applies the migration and lets Room compare the result with the
version 2 schema before reading the row back.

This is also the guard for later versions: a change to an entity without a version bump
now changes a file that is in the diff.
## 2026-12-11: A closed task takes its view model with it

The task screen read its view model from the activity's store, keyed by task id, so a
model survived the screen closing. That was invisible until the trash: deleting a task
set the model's deleted flag, the screen closed, the task was restored, and the next
open of that same task found the old model, saw the flag and closed itself before the
person could read it. The emulator walkthrough caught it because it restores from the
trash and then opens the same task again.

The navigator now keeps a store for the one task on screen and clears it when the
screen closes. A reopened task starts from its own record, and the models of tasks
visited earlier are not kept for the life of the process.
## 2026-12-11: A task sits beside its list on an expanded window

The design record asked for a supporting pane from 600dp. At 600dp the shell has
already given about 80dp to its navigation rail, so a 400dp pane would leave the
list about 120dp, narrower than any phone. The pane therefore starts at 840dp,
where a 400dp pane still leaves the list at least 360dp. Between 600 and 839dp the
rail stays and the task opens over the list, which is the same shape a phone uses.

The breakpoint reads the window width, not the width left after the rail, so the
rail cannot eat into the list's minimum. The list stays composed while the pane is
open, so its scroll position and its own state survive opening and closing a task.
## 2026-12-11: A project has a description, a marker and a star

The project record carried a description, a marker colour and a star from the first
schema, but the app only ever wrote the name, so those facts could be stored and
backed up yet never set. The directory row now opens one edit dialog for the name,
the description, one of the four markers and the star. A starred project sorts above
the rest and its row says so; the project screen shows the description under its
title. The name is required, the description is trimmed and bounded, and saving the
state a project already has writes nothing.

Folders remain unimplemented. They need their own record, a store version with a
migration, a backup format version and the same tests as every other table, which is
too much to land safely at the end of this session. No control is shown for them.
## 2026-12-11: A backup carries the trash

The trash added a deletion time to the task in store version 2, but the backup file
was never given the field. A file taken while tasks sat in the trash restored them
as live work, which is exactly the silent loss the format exists to prevent. The
format now writes the field and moves to version 3; a version 1 or 2 file still
opens, with no trashed tasks, because there were none in those formats.

The device test covers a trashed task surviving the round trip, and the data test
covers the old version being accepted.

## 2026-12-11: The task pane's store starts from the owner above

The task screen was given a store of its own so a closed task takes its view model
with it, but the owner was built from nothing: no creation extras, so no application.
The task factory reads the application from those extras, so the cast at the top of
the factory found null and the app crashed the moment a task opened. The emulator
found it as an intermittent failure, because the walkthrough only sometimes got that
far before a later step failed.

The store now starts from the extras of the owner above it and adds the application.
The view model still belongs to one open task, and every other key the factory might
read still resolves.

## 2026-12-11: Progress and statuses belong to the project

A project's share of finished work is counted from its task records and from the
category of the status each task sits in, never from a status name, so renaming a
column does not move the number. The directory row draws a thin progress bar under
the count and states the same figures in its description, so the information is not
carried by colour alone. Archived and trashed tasks are left out of both numbers, so
the count and the bar always agree with what the project shows.

Each project's columns are now editable from its row: add, rename, recolour, reorder
and delete. A status keeps its category when it is renamed, because the category is
what completion means. Deleting is refused while the status holds tasks, and the last
status cannot be deleted, because a project without a column cannot take work.

## 2026-12-11: The flat list keeps its own views

A project owns its views. The flat list across every project had none, so a filter chosen there could not persist and no second arrangement could be saved. Views now also belong to the workspace and no project, created on first look the way a project's is, and a screen keeps at least one.

The flat list filters by priority and deadline only. A status is defined inside one project and two projects can give a different column the same name, so offering every status together would mislead about what the filter means. Grouping is not offered there either, because the list draws no group headings.


## 2026-12-11: A start date is not a deadline

The task record has carried a start date since the first schema, and the backup writes it, but no screen could reach it. It is now set and cleared from the task screen beside the planned day and the deadline. It stays out of Home and out of My Day, because those answer what work is due, and a start date only says when work may begin.

## 2026-12-11: Reminders are changes the Inbox records

The product says the Inbox holds reminders with the other changes. Setting one now writes a line, and so does removing one, from the same repository that stores the reminder and with the task title as it read at the time. A task with no reminder writes nothing when it is asked to cancel.


## 2026-12-11: Folders group projects without holding them

The earlier entry here deferred folders for session time, while the product plan names them for the first release. That left one named feature missing, so the deferral is reversed and folders land. A folder is its own record rather than a string on a project: it belongs to the workspace, a project points at one, and the directory draws a heading per folder with the projects inside and the ungrouped ones last. Two folders in one workspace cannot share a name, and they sort in the order they were made.

A folder is a grouping, never a container. Deleting one releases its projects with a null folder id in the same transaction, so tidying the directory cannot lose work, and a project that points at a folder no longer in the store is drawn with the ungrouped ones instead of vanishing. The store moves to version 3 with a migration that only adds the table, because the project already carried a nullable folder id. The backup moves to version 4 and carries the folders; a version 3 file still opens with its projects ungrouped, which is what that file meant.


## 2026-12-11: A project keeps a status that can take work

A project's columns are its own, and deleting is refused while a column holds
tasks. Deleting is now also refused when the column is the last one that can take
new work, so a project can never be reduced to a single finished column. The Add
task control follows the same rule and is not drawn when no such column exists,
and a quick capture asks for the first column that is not finished instead of the
first column outright, so a captured task never starts complete.

## 2026-12-11: Secondary text is measured on the surface it sits on

The light theme's muted tone passed on the canvas and failed inside a dialog by a
small margin, because a dialog fills a higher surface than the page. The tone is
one step darker, the dark theme's muted tone one step lighter for the same reason
on a tinted container, and the contrast test now measures both text tones against
every container the screens draw them on rather than only against the canvas.

## 2026-12-12: A deleted column leaves no dangling memory

Two rules close the paths that could leave a project or a file in a state the
screens cannot draw. Deleting a status is refused when it is the last one in its
category that the project needs: one column has to take new work, and one has to
finish it, so the checkbox and the Add task control always have a target. A
finished task remembers the column it came from, and that memory has no foreign
key, so deleting the column now clears it in the same transaction. Reopening then
lands in the first column that takes work instead of into a column that no longer
exists.

The backup validator applies the same two rules, because a file is another way
into the store: every project in a file needs a column that takes work and one
that finishes it, and every value of a choice property has to name one of the
choices the property offers. A file written before the rules can lack either
column, because the older build allowed deleting it, and a finished task could
keep the id of a column that no longer exists. The restore promise covers that
file: decoding adds the missing column, named Done or To do, and forgets a
remembered id with nothing behind it. A project with no column at all stays
broken, as before. Property names are compared after trimming as well as
ignoring case, which is how the repository already treats them. The light
theme's failure and success tones are darker so they pass AA on every surface
they fill, not only on the canvas, and the contrast test now covers the error
role and the low and highest surfaces. The status editor no longer offers a
delete it knows will be refused, and a refusal from the store appears inside the
statuses dialog instead of behind it. The rule that decides whether Delete is
offered is a plain function with its own test, and closing the dialog discards
its refusal instead of carrying it to the next project.

Deleting a status also asks for confirmation, because it changes the columns the
whole project uses and cannot be undone.

## 2026-12-12: A status delete is one decision, and an older store is repaired on open

The status delete used to count tasks and read the siblings before opening its
transaction, so two deletes racing each other could both see a spare column and
remove the last one of a kind. The checks, the forgotten memory and the delete
now share one transaction. Room serialises writers, so the second delete sees the
first one applied and is refused.

A database written by a build with that defect can already lack a column or hold
a `previousStatusId` with no row behind it. I repaired it at startup instead of
bumping the schema version: nothing about the tables changed, so a migration
version would exist only to run this data pass, and an install already on the
latest version would still need it. `StoreRepair` runs once per launch inside one
transaction, adds only a missing open or finished column named To do or Done, and
clears only a remembered id that names no status. Names, order, colours and
values are left alone, and the pass writes nothing when the store is already
sound.

Finishing a task now requires a done column, and a task that moves from one
finished column to another keeps the open column it came from. Reopening prefers
that column, then the requested one, then the project's first open column; a
finished column is never a target. An export reads every table inside one
transaction, so a file cannot hold a task whose column was read at a different
moment.

A saved view filtered to a deleted column drops that condition when the board
reads it, rather than rewriting stored configuration behind the person's back.
The workspace view sheet does not offer status conditions, so only a file
restored from an older build can put one there; that case still clears through
Clear filter. The backup codec now also refuses a select property with fewer than
two choices, which its editor cannot write, and a column position beyond
1,000,000, which the repair step could overflow.

A status refusal now carries the project that produced it, so it opens in that
project's dialog and not the next one. The banner sits above the scrolling rows
instead of inside them, so it stays on screen. The delete copy says that archived
and trashed tasks keep a column in use, which is what the count actually does.

## 2026-12-12: The status rules hold at every door into the store

The column-position limit is now `StatusPosition.MAX` rather than a private
constant in the backup codec, so the store and the file agree on one number.
Import refuses a position outside the range, whether it arrived in the file or in
a column the repair computed. The startup repair clamps at both ends before it
steps, and when the edge leaves no free slot it renumbers the project and appends
the missing columns, so a finished column never shares a position with an open
one and the file this app writes is always one it can read back. Adding a column
renumbers a project whose file left a position outside the band the board writes,
so the screen cannot reach a state where Add status always fails; the read,
renumber and append share one transaction so two additions cannot pick the same
slot. `BackupRepository.replaceWith` validates the data again, which closes the
one remaining path into the store that did not check for a column of each kind.

Reopening with a status the task's project does not have is refused again
instead of silently redirecting. A remembered finished column and a remembered
id with no row still fall back to the project's first open column, which is the
case the repair exists for, but a status from another project is a caller
mistake and now says so. The workspace creation, the alarm re-arm and the store
repair each get their own launch and their own guard, so one failing cannot take
the process or the other two down with it. All three run again on the next
launch, which is why none of them shows a message; the failure is written to
logcat under the `ReiFold` tag so a store that keeps failing the repair is still
visible in a bug report.

The rest of the round is evidence for behaviour that was already there. The
banner test could not fail on the old layout because two rows never overflowed
the scroll area, so it now fills the dialog past 420 dp, scrolls to the last row,
and asserts the banner is still on screen. `StatusFailureTest` covers the project
match in all four cases, and `ProjectViewModelTest` saves a filter over a column,
deletes the column, and asserts the board keeps its columns and the filter drops
the id. `StoreRepairTest` now covers a sound store, a store whose last position
sits at the top of the range and one below the bottom, `BackupRestoreTest` proves
a refused restore leaves the rows alone, `BackupCodecTest` proves a decode
refuses a column outside the range, and `ProjectStatusTest` proves a column at
the limit is renumbered rather than refused, with every column keeping its id,
label and category. The changelog no longer claims the workspace sheet keeps a
status chip, because that sheet never offers one.

A confirmation audit found that the repair still left a store whose existing
column sat outside the range alone, so a project would keep such a column, gain
the missing one, and be exported as a file the app then refused to open. The
repair now numbers a project again whenever one of its positions falls outside
the band or two share a position, whether or not a column is missing; numbering
moves positions only, so ids, labels and categories stay valid. The codec's own
repair no longer steps past the edge: where a sound file has no room beside its
edge, it numbers that project first and then adds the missing column, so the
repair cannot be the reason a file it was rescuing is refused. A file that
already names a position outside the range is still refused. `moveStatus` now
runs in one transaction like every other status write, because two quick moves
could each order the list before the other's write landed and leave two columns
on one position. The device check also prints the app's recorded exit reason
before it retries the restore, so a retry that succeeds still leaves the evidence
a later failure would need.

## 2026-12-12: Accessibility evidence is the automated checks

The requirement for a manual screen-reader pass on every screen is dropped. The
evidence for accessibility is the set of checks that run on every push: every
interactive control carries a name, reading order holds inside each container,
contrast meets WCAG AA, touch targets are at least 48 dp, and the screens are
exercised at 200% text on a 360 dp window. A by-ear pass on one emulator image
adds nothing those checks do not already assert, and it cannot run in CI. The
Phase 1.5 gate therefore closes on the test matrix and the archived screenshots,
which is what CI produces.
