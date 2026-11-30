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

## 2026-12-01: Handoff v1.5 adopted

The product, design and engineering rules in this repository follow handoff
v1.5. The research and design gate precedes production UI, Phase 0 precedes
Phase 1, and the copy, visual and quality gates in `AGENTS.md` apply to every
change.
