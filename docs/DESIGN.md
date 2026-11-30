# Design

ReiFold is one product across five destinations and, later, seven task views.
This page records the visual system that keeps them consistent. Values live in
`core/design/theme`; screens read tokens and never hard-code a colour, radius,
text size or spacing step.

## Character

Capable, calm, precise. Hierarchy comes from type weight and spacing, not from
decoration. Accent colour marks selection and actions; it never encodes status,
priority or error.

Copy is part of the design. Labels, empty states and errors follow
[`CONTENT.md`](CONTENT.md), and a screen that reads as generic or padded is not
finished, however it looks.

## Direction

One structural idea carries the identity: a fold. The mark is a folded tile, a
module header creases into the rows it names, and a detail pane opens from the
edge it belongs to. Because the idea is structural, it survives every screen and
does not need decoration to be recognisable.

Everything else stays quiet. One accent for selection and the primary action,
hairlines between rows, small radii, elevation only for overlays. Every view of a
task edits the same task, so the interface never becomes a second source of
truth.

## Mark

The ReiFold mark is a tile with its top-right corner peeled away, leaving a gap
along the crease. It is drawn as vector paths, so it scales from the 24dp About
row to the adaptive launcher icon without a bitmap.

- Foreground: `#F4F6F9` on a `#1D2430` background.
- Adaptive icon in `mipmap-anydpi-v26`; the `-v33` variant adds the monochrome
  layer used by themed icons.
- The mark is decorative inside the app and carries no content description; the
  row around it supplies the text.

## Colour

| Role | Light | Dark | AMOLED |
| --- | --- | --- | --- |
| Canvas | `#FFFFFF` | `#101318` | `#000000` |
| Quiet surface | `#F7F8FA` | `#1D232C` | `#101318` |
| Raised surface | `#FFFFFF` | `#242B35` | `#141920` |
| Primary text | `#151A22` | `#F1F4F8` | `#F5F7FA` |
| Secondary text | `#687180` | `#A4ADBA` | `#A4ADBA` |
| Outline | `#E3E7ED` | `#303946` | `#252B34` |
| Accent | `#53657E` | `#A9BBD3` | `#A9BBD3` |

Status, priority and failure use their own roles, defined once in
`SemanticColors` and available through `LocalSemanticColors`. Light values:
success `#23845B`, warning `#9A6114`, danger `#C34D54`, info `#3D6B8F`.

The accent is a choice of four muted colours. Each one owns only the primary
roles; the canvas, surfaces and semantic roles never change.

| Accent | Light | Dark |
| --- | --- | --- |
| Slate (default) | `#53657E` | `#A9BBD3` |
| Indigo | `#46527C` | `#AEB9DC` |
| Moss | `#4B6152` | `#A7C2B1` |
| Clay | `#7A5245` | `#D3AF9F` |

Every pair used for text meets WCAG AA. `ContrastTest` and `AppearanceTest`
recompute the ratios for every accent in every theme in CI, so a palette change
that breaks a pair fails the build.

## Type

System sans, sizes in sp so the user's font scale applies.

| Role | Size | Line | Weight |
| --- | --- | --- | --- |
| Screen title | 24 | 32 | semibold |
| Section title | 17 | 24 | semibold |
| Task title | 16 | 24 | medium |
| Body | 15 | 22 | regular |
| Button | 14 | 20 | medium |
| Metadata | 13 | 18 | regular |
| Group header | 12 | 16 | medium, uppercase, 0.6 tracking |

A task title wraps to two lines. Metadata moves to its own line on narrow
screens rather than shrinking the text. Ellipsis is for secondary labels only.

## Shape and spacing

Radii: 8dp for chips and inputs, 12dp for cards and row groups, 20dp for sheets
and dialogs. A pill is reserved for the completion control.

Spacing runs on a 4dp grid: 4, 8, 12, 16, 20, 24, 32, 40, 48. Phone gutters are
16dp, medium windows 24dp, expanded windows 32dp.

Lists use hairline dividers inside one surface. Rows are not individual cards,
and only sheets and dialogs carry elevation.

## Components

One implementation each, shared by every screen:

| Component | Role |
| --- | --- |
| `ScreenColumn` | Page frame: title, optional supporting line, gutters, vertical rhythm |
| `WorkspaceBar` | The workspace name and the fact that it lives on this device |
| `SectionLabel` | Uppercase group header |
| `Module` | One titled surface that holds a group of rows |
| `ModuleMessage` | Honest statement of what a module will hold |
| `BrandMark` | The mark, sized by the caller |
| `TaskRow` | List row (Phase 1) |
| `TaskCard` | Board card (Phase 1) |
| `StatusChip` | Status with its semantic category (Phase 1) |
| `PriorityIndicator` | Priority, independent of the accent (Phase 1) |
| `ViewSwitcher`, `ViewToolbar` | Saved views and their configuration (Phase 1) |

Controls appear only when their behaviour exists. A disabled or placeholder
control is not used to suggest a future feature.

## Adaptation

Phones show one pane with bottom navigation. Medium windows use a navigation
rail. Expanded windows add a supporting pane for task detail and let board
columns use the available width. A window resize preserves the destination,
selection, drafts and scroll position.

## Motion

120 to 220 ms for common transitions, used to explain expansion, navigation and
saved state. No parallax, overshoot or idle animation. The system reduced-motion
setting is respected, and haptics fire only on completion, reorder confirmation
and destructive confirmation.
