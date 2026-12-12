# Changelog

ReiFold is pre-release. This page records changes to the native application and
the browser prototype.

## Unreleased

### Android

- Five destinations with adaptive navigation: Home, Work, My Tasks, Inbox, You.
- Screen-specific layouts: overdue, My Day, the coming week and the projects on
  Home, projects and archived on Work, the flat task list, the day's record in
  Inbox, appearance and about in You.
- Back returns to Home before it leaves the app, and each destination keeps its
  scroll position.
- Workspace bar with the mark, the workspace name and a statement that the data
  is on this device.
- Light, dark and AMOLED themes with four accents that persist across restarts.
- Three row densities, compact, comfortable and relaxed, chosen in You and kept
  across restarts. Density changes the space a row takes, not its text size, so
  the device font setting still applies.
- Text shared from another app survives the process being killed, so the capture
  dialog opens with the text that was shared.
- The emulator walkthrough now checks density, twice the text size, search and
  quick capture, and archives a screenshot of each.
- Design tokens for colour, type, shape and spacing, with contrast tests that
  fail the build below WCAG AA.
- Folded-tile mark, adaptive launcher icon and themed-icon layer.
- Emulator check for navigation, back behaviour and appearance persistence.
- Work lists the stored projects with their task counts, creates a project in a
  dialog, and archives or restores one from its row. Opening a project shows its
  tasks, adds one with an optional due date, and completes or reopens it by
  tapping the row. Completing moves the task to the project's done status and
  reopening returns it to the status it came from.
- Work groups its projects into folders. A folder is created from the directory
  and renamed or deleted from its heading; a project moves into one from its edit
  dialog. Deleting a folder leaves its projects in the directory. The folder
  travels in the backup beside the project that points at it.
- Home reads the stored tasks: overdue work with its project and due date, then
  work due or planned for today. A row opens the task, and the task leaves Home
  as soon as it is completed.
- My Tasks lists every open task from every project, soonest deadline first and
  undated work last, with the project each task belongs to. Completed and
  archived work drops out of the list.
- A task opens its own screen: status, priority, due date and note are rows that
  open a menu, a picker or an editor, and a rename sits in the screen's header.
  Every control writes through the one task record, so a change appears in the
  project, on Home and in My Tasks before the screen is left.
- A task can be archived from its screen after a confirmation that says where it
  goes. It leaves Home, My Tasks and the project list, waits in the project's
  Archived module, and returns from there with Restore. Both moves write an
  activity line.
- A project draws its tasks as a list or as a board, chosen beside the project's
  name. A board keeps one section per status in the project's own order and
  counts each one. A wide window draws the sections as columns that scroll
  sideways; a phone stacks them down the page, so no card is cut in half at the
  screen edge. The choice is stored with the project's view, so the project
  reopens in the layout it was left in.
- A project's tasks can be filtered by status, priority and deadline from the
  header of the task module. The filter is stored with the project's view, so
  reopening the project keeps it, and a filter that hides every task says so and
  offers Clear filter instead of looking like an empty project.
- A view also keeps its sort, its grouping and the secondary properties its rows
  show. Sort by manual position, deadline, priority, title or created or updated
  time, in either direction. Group by status, priority or deadline, or not at
  all, and choose whether a row carries its status, deadline, priority or note.
  The view options sheet edits all three together, and the control that opens it
  wears the accent while the view differs from the default.
- A project keeps several saved views. A new view starts from the one in use and
  becomes the one the project opens with. Any view can be renamed, reset, or
  deleted, and switching views changes only which one the project opens with.
- A task can carry a checklist of steps. A step keeps the order it was added in,
  ticking it changes only that step, and purging the task takes its steps with
  it.
- A board card can be moved to another status from its own move control. The move
  writes the status and places the card at the end of the project's manual order,
  and completing a card writes the same position.
  A reset clears the filter, order, grouping and row details and keeps the
  layout. A project always keeps at least one view.
- A task can be planned for a day, which is what Home's Today section reads, and
  a deadline can carry a time in the zone it was chosen in. Rows show the time
  beside the date, and clearing a deadline clears its time.
- A task can carry a reminder at a chosen day and time. The reminder arrives as a
  notification that opens the app, is put back after a restart or an update, and
  is not saved when notifications are off, because it could not reach you.
- A task can carry tags. Naming a new tag on a task creates it and attaches it,
  and the same name in different case is one tag. Taking a tag off a task leaves
  it for the next task, and deleting a tag takes it off every task.
- A project can define properties of its own: text, number, date, one choice,
  several choices, checkbox and link. A value of the wrong type is refused, and
  deleting a property removes its value from every task in the project.
- Backups now carry the property definitions and values. A backup file from the
  previous version still restores.
- My Tasks has a search field that narrows the open tasks by title and note as
  you type. Quick capture opens from the Home and My Tasks headers, and sharing
  text to ReiFold from another app starts a new task with that text as its title.
- Deleting a task moves it to the project's Trash. It leaves Home, My Tasks, the
  project list, the board and the project's count at once, and waits in the Trash
  module with the day it was deleted. Restore returns it to where it was, and
  Delete forever removes it after a second confirmation.
- You can export a backup file from the You screen and restore one. The file is
  not encrypted, and the screen says so. A restore checks the whole file before
  it changes anything, and then replaces what is on the device in one step.
- Inbox reads the changes the app recorded, newest first and grouped by day.
  Creating, completing, reopening and archiving a task, and creating,
  renaming, archiving and restoring a project, each write one line with the
  title or name it had at the time. The line is written with the change in
  one transaction, so history cannot disagree with the store.
- The emulator check creates a project, adds a task due today, filters the task
  out, checks the filter survives leaving and reopening the project, clears it,
  switches the project to the board and checks the layout is kept, finds the task
  on Home, opens the task, archives it, finds it under the project's Archived
  module, restores it, completes it from its own screen, reads the project's task
  count, archives the project, then finds the task, the restore and the archive in
  Inbox before it tests back behaviour.
- Local store for the canonical task model: one workspace, projects with their
  own statuses, tasks, checklists, tags, custom fields, saved views, activity and
  reminders. Repositories are the only write path, and project creation writes
  its statuses in one transaction.
- Device tests for the storage rules: a personal workspace is created once,
  archiving is reversible, deleting a project takes its tasks with it, a task
  cannot borrow another project's status, a status holding tasks cannot be
  deleted, a date-only deadline does not move, a project's view is created once
  and keeps its layout, and a view keeps its filter when its layout changes.
- Android auto-backup is off, so the task database is not uploaded off the
  device by the platform.
- A task carries a start date beside its planned day and its deadline. The start
  date says when work may begin, so it never moves a task between Home's modules;
  it is set and cleared from the task screen.
- Setting or removing a reminder writes a line in the Inbox, so the day's record
  shows the reminder beside the moves and completions it sits among.
- You states the local profile, which is the workspace and nothing else, and
  answers four questions about views, where the work lives, backups and
  reminders. The restore confirmation survives the app being killed while the
  file is being read.
- The emulator check opens every destination at twice the text size, and again at
  360 dp wide, and archives a screenshot of each.
- My Tasks carries the same two controls a project does: a filter over
  priority and deadline, since a status belongs to one project and the same name
  can mean a different column in another, and saved views over the flat list.
  The view records the filter, the order and the row details, so the list opens
  the way it was left and a second view asks the same tasks a different question.
- The emulator check filters the flat list to nothing, clears the filter, saves a
  new view under a name it types, and reads that name back as the list's view.
- Home states the day in four parts: what is overdue, My Day, the coming week,
  and the projects the work belongs to with how much of each is finished. A
  task appears in one of the first three and never twice. Each project row opens
  the project over Home, and All projects switches to Work when more than three
  projects exist.
- Deleting a status asks for confirmation first. The refusal names every reason:
  the status still holds tasks, or the project would lose its only column that
  takes new work or its only column that finishes work.
- A project can no longer be left without a column that can finish work or one
  that can take new work, in the store or in a backup file. A finished task that
  remembered a deleted column is forgotten by it, so reopening lands in a column
  the project still has, and the file that task exports can be restored again. A
  file from a build that allowed deleting either of those columns opens with the
  missing column added, and a task that remembers an id the file does not carry
  opens without that memory, so the work in it is not refused.
- The status editor does not offer Delete for the only column of its kind, and
  says why; a refusal from the store appears inside the statuses dialog rather
  than behind it, and closes with it rather than following to another project.
- A backup file is refused when a choice property carries a value outside its
  offered choices, or when two properties in one scope differ only by spacing
  and case.
- The light theme's failure and success tones meet WCAG AA against the surfaces
  they fill, and the contrast test now measures each tone on its own container.
- Deleting a status is decided and written in one transaction, so two deletes
  cannot remove the last column of a kind between them.
- Finishing a task that already sits in a finished column keeps the column it
  came from, so reopening never lands in a finished column.
- Export reads the whole store inside one transaction, so a file never holds a
  task whose column is missing from the same file.
- A saved view filtered to a deleted column drops that condition and keeps the
  rest, so the board still draws its columns and every condition still in force
  keeps its chip.
- A backup file is refused when a choice property offers fewer than two choices,
  or when a column position is beyond what the board can hold. Restoring one is
  checked against the same rules before it is written, so a store never opens
  without a column of each kind.
- A project whose stored column order has left the range the board uses, or has
  two columns in one place, is numbered again on the next launch, so the app
  cannot export a file it would then refuse to open. A file whose columns sit
  exactly at the edge of that range is numbered before the missing column is
  added, so the added column stays inside it; a file that names a position beyond
  the range is still refused.
- Moving a column up or down is decided and written in one transaction, so two
  quick moves cannot leave two columns in one place.
- A status refusal names the project it came from, and the message stays above
  the scrolling list instead of scrolling out of view. The confirmation and
  error copy now say that archived and trashed tasks also keep a status in use,
  and the error says nothing was changed.

### Browser prototype

- Folded-tile mark in the header and as the tab icon.
- Plain wording for import, restore, backup and activity messages.
- Data summary names its contents instead of its record types.

### Repository

- Interface copy rules in `docs/CONTENT.md`, checked in CI.
- Design system documented in `docs/DESIGN.md`.
- Navigation sits beside the content: a bottom bar on phones and a rail from 600dp, so the last row of every screen stays reachable.
- A task is captured from every entry point the product names: the Home and My
  Tasks headers, a project's list row, each open board column, and text shared
  from another app. A finished board column offers no add control.
- The delete confirmation says Move to trash, so the row that starts the action
  and the button that finishes it no longer share one word.
- The emulator walkthrough also archives the view options sheet, the move sheet,
  the delete confirmation and the project trash.
- A list module draws two hundred rows and then offers the rest behind Show more, so a project holding thousands of tasks still opens quickly. The count above the list stays the whole count, and nothing is hidden from search, the board or a backup.
- The emulator walkthrough retries a row tap the emulator dropped, and reports the
  screen it expected rather than a section title, so a slow tap does not read as a
  broken product.
- A backup is written through the system save picker, and the walkthrough wipes the
  app, reads its empty workspace, restores that file and reads the task, project and
  count back out of it. The restore confirmation says Replace and restore, so no two
  controls share one word.
- The exported database schemas for versions one and two are kept in the
  repository. A device test replays a real version 1 database, applies the trash
  migration and has Room validate the result against the version 2 schema, then
  reads the task back.
- A task deleted and then restored from the trash opens normally. The task screen
  kept its view model after closing, so the reopened task still believed it had been
  deleted and closed itself at once.
- An expanded window keeps Home, My Tasks or a project list beside the open task
  instead of replacing it, so the list keeps its place and the next task is one
  tap away. A medium window keeps the rail and opens the task over the list.

- The device walkthrough covers the AMOLED theme, the navigation rail, the
  supporting pane, a medium window and the About section, and archives each. It
  closes capture with Cancel instead of back, so a hidden keyboard cannot swallow
  the dismissal, and it leaves a screenshot when a text it needs is missing.
- A project's name, description, marker colour and star are edited from its row.
  A starred project sorts above the rest and its row says so, and the project's
  screen shows its description under the title.
- A backup keeps a task in the trash as trashed. The format now writes the
  deletion time and is version 3; older files still open.
- A project row shows how much of its work is finished, counted from the category
  of the status each task sits in, so renaming a column does not move the number.
- Each project's statuses are added, renamed, recoloured, reordered and deleted
  from its row. A status holding tasks cannot be deleted, and the last one stays.
- Opening a task no longer closes the app. The task's own view model store is
  given the application it reads, so the task screen opens on every window size.
- Android can take the process away while a view is being named or sorted. The
  view options sheet keeps its draft sort, grouping and properties, and the name
  dialog sits in the screen's own saved state, so the sheet and the typed words
  return together. The walkthrough kills the process for real and reads a new pid
  before it counts the words as restored.
- A naming dialog puts its keyboard away when it closes, so the keyboard cannot
  sit over the screen underneath and take the next tap.
- A project always keeps a status that can take new work: the last one cannot be
  deleted, Add task is not offered when none is left, and a quick capture never
  lands in a finished status.
- Light-theme secondary text is a step darker, so the text inside dialogs and
  chips passes AA contrast as well as the text on the page.
- Restoring a backup refuses the states the database would refuse: duplicate tag
  names or ids, duplicate checklist ids or tag links, a missing or second personal
  workspace, a saved view tied to another workspace's project, a previous status
  from another project, a tag and task from different workspaces, a project
  without a status or without one of the two kinds it needs, two pending
  reminders for one task, two properties with one name,
  and a custom value stored in a column its property does not read. A refused file
  leaves the existing data untouched.
