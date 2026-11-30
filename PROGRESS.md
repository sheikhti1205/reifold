# Progress

Current phase: **Phase 0, native shell and design foundation.**

## Done

- Repository, Apache-2.0 licence, public Pages deployment for the browser
  prototype.
- Android project: single activity, Compose, adaptive navigation with the five
  destinations, DataStore appearance preferences, Material Symbols Rounded.
- Shell composition: workspace bar, one module per screen group, status bar and
  cutout insets, back returns to Home before leaving the app.
- Screen-specific content: Home (overdue, today), Work (projects, archived),
  My Tasks (all tasks), Inbox (today), You (appearance, about).
- Design foundation: colour roles for Light, Dark and AMOLED, type scale in sp,
  8/12/20dp radii, 4dp spacing grid, semantic status colours, WCAG AA contrast
  tests for every accent in every theme.
- Four muted accents that own only the primary roles and persist across
  restarts.
- Brand: original folded-tile mark as vector, adaptive and monochrome launcher
  icon, in-app `BrandMark`.
- Interface copy rules with a repository check and a rendered-copy test.
- Android CI builds a debug APK and runs unit tests and lint on every push.
- An emulator job installs the APK, visits every destination, checks back
  behaviour and proves the theme and accent survive a restart.

## Next

1. Read the emulator run: destination switching, theme persistence, insets and
   screenshots. Fix what the screenshots show.
2. Add Room and Hilt through KSP once a stable KSP release for Kotlin 2.4.21 is
   confirmed in CI.
3. Phase 1: project and task data, then List and Board over one task stream.

## Open

- Gate 0 is not passed until the emulator job runs green; no screenshot has been
  read yet.
- Room and Hilt code generation is pending a verified KSP release.
- Search and quick create are not presented yet, because there is no data to
  search or create.
- The browser prototype predates the current design system and still uses its
  original palette.

## Gates

| Gate | State |
| --- | --- |
| Research and design | Passed |
| 0: shell | In progress |
| 1: Personal Workbench | Not started |
| 1.5: hardening | Not started |
