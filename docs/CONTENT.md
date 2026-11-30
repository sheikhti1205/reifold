# Copy

Interface text is part of the product. A screen that reads like filler undoes a
screen that looks finished, so the rules below apply to every string a person
can see: buttons, labels, help text, empty states, errors, notifications, the
README and the pages in `docs/`.

## Voice

Write to one person, in the present tense, about the thing in front of them.

- Name the action and the object: "Download backup", not "Get started".
- Say what happens and what it costs: "Replaces this workspace", not "Continue".
- Prefer the shortest sentence that stays true. If a sentence needs a second
  clause to be accurate, keep the clause and cut the adjectives.
- Use sentence case for headings and buttons. Use the product's own vocabulary:
  task, project, status, view, workspace, backup.
- Say "you" for the person and "ReiFold" for the product. Avoid "we".

## Words

Do not use these on any surface, in any form:

| Avoid | Write instead |
| --- | --- |
| seamless, effortless | the concrete result |
| robust, powerful, comprehensive | what it does |
| revolutionary, cutting edge, next generation | nothing. Delete the claim. |
| supercharge, unleash, elevate, empower | the action |
| leverage, utilize | use |
| best in class, world class, state of the art | nothing |
| designed to, everything you need | the feature, stated plainly |
| delve, in today's, it's worth noting, that said | start with the point |

Also avoid:

- Em dashes and en dashes. Use a full stop, a comma, or "to" in a range
  ("1 to 100").
- Exclamation marks, emoji, and all-caps emphasis.
- Marketing superlatives, predicted outcomes, and claims about the future.
- Placeholder text: lorem ipsum, "coming soon", fake sample data.

## Consumer surfaces

The app is used by people, not by its authors. On any screen a person can open,
do not show:

- data-model or implementation terms: schema, JSON, CSV, TSV, payload, entity,
  serialized, timestamp, boolean, migration, repository;
- internal identifiers, file formats, storage details, or sync mechanics;
- diagnostics, logs, or error text from a library.

Technical vocabulary belongs in `docs/ARCHITECTURE.md`, `app/README.md`, and code
comments, where the reader has asked for it.

## Errors

An error says what went wrong, what was kept, and what to do next, in that order.
It never blames the person.

- "This file comes from a version ReiFold cannot read. Nothing was changed."
- "Row 4 has a quotation mark that is not closed."
- "Restore needs a complete ReiFold backup file."

## Empty states

An empty state names the screen, says what will appear there, and offers the one
action that fills it. It does not describe the implementation or apologise.

- "No projects yet. Projects keep related tasks, their statuses and their views
  together."
- "No changes yet. Edits, status moves, imports and archive actions appear here
  as they happen."

## Review

Copy is accepted when it has been read in the rendered interface, not in the
source.

- Check the screen at 320 dp wide, at standard and large text, in light, dark
  and AMOLED.
- Check the empty, loading, error and success states, and the keyboard.
- Read every control aloud. If a label needs the surrounding code to make sense,
  rewrite the label.
- A screen that reads as generic, padded or mechanically written is not done.

## Enforcement

Two checks run in CI and must pass before a change is merged:

- `node scripts/check-copy.mjs` scans every tracked text file for em and en
  dashes, the words above, placeholder copy, and data-model terms in the
  Android string resources. The word lists live in `scripts/copy-rules.json`.
- `node --test app/tests/copy.test.cjs` renders every prototype screen and checks
  the visible text against the same lists, so a string cannot pass by being
  assembled at render time.

Commit subjects follow the same rules: describe the change, do not narrate the
work.
