# Progress

Current phase: **Phase 0, native shell and design foundation.**

## Done

- Repository, Apache-2.0 licence, public Pages deployment for the browser
  prototype.
- Android project: single activity, Compose, adaptive navigation with the five
  destinations, DataStore appearance preferences, Material Symbols Rounded.
- Design foundation: colour roles for Light, Dark and AMOLED, type scale in sp,
  8/12/20dp radii, 4dp spacing grid, semantic status colours, WCAG AA contrast
  test in CI.
- Brand: original folded-tile mark as vector, adaptive and monochrome launcher
  icon, in-app `BrandMark`.
- Interface copy rules with a repository check and a rendered-copy test.
- Android CI builds a debug APK and runs unit tests and lint on every push.

## Next

1. Research and design gate: twelve inspected sources across four categories,
   three distinct design explorations, one recorded decision.
2. Phase 0 screens: replace the shared empty template with screen-specific
   compositions for Home, Work, My Tasks, Inbox and You.
3. Emulator job in CI for install, navigation, theme persistence and
   screenshots.

## Open

- Gate 0 is not passed: no on-device evidence yet for destination switching,
  theme persistence, launcher icon or the About mark.
- Room and Hilt code generation is pending a KSP release compatible with
  Kotlin 2.4.21.
- The browser prototype predates the current design system and still uses its
  original palette.

## Gates

| Gate | State |
| --- | --- |
| Research and design | In progress |
| 0: shell | Not passed |
| 1: Personal Workbench | Not started |
| 1.5: hardening | Not started |
