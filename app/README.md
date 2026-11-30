# ReiFold web prototype

This folder is the browser prototype of ReiFold: a local-first project workspace. Tasks,
measurements, send-cost points, a release gate and an activity history live in one JSON
document that the browser app and the command-line tool share.

The prototype documents the product idea and runs as a demo. The native Android
application described in `../docs/` is the shipping product and does not reuse this
JSON storage model.

There is no build step and no runtime dependency. `app/model.js` holds the workspace
rules and loads both as a browser global (`ReifoldModel`) and as a CommonJS module.

## Layout

```
app/
  index.html            the workspace app
  app.js                board, task editor, navigation and browser storage
  views.js              Insights, Activity and Settings
  styles.css            Material color, type, shape and layout tokens
  model.js              workspace schema, imports, CSV export and commands
  cli.cjs               terminal interface to the same model
  workspace.schema.json JSON Schema for a full workspace backup
  tests/                node:test suites for the model, views and CLI
```

## Run the workspace app

Serve the `app` folder as static files and open `index.html` through that server. Any
static host or reverse proxy works. For local development, a static file server such as
`python -m http.server 8080 --directory app` works; open `http://localhost:8080/`.

### Where the first workspace comes from

- Served over HTTP(S), the app starts with an empty workspace. A workspace already saved
  in that origin's browser storage is restored on later visits.
- Opened from `file:`, the app automatically tries the optional local snapshot
  `workspace.local.js`; without it the app starts empty and shows a notice.
- On HTTP(S) from a private host, add `?snapshot=local` to load that same optional
  snapshot once. The snapshot is local-private and kept out of the public tree; the
  public app never requires it.

### Use one stable HTTPS origin

The app keeps its workspace in browser storage, which is scoped to the origin: scheme,
host and port. Treat one HTTPS address as the canonical home of the workspace.

- On the same browser profile, load the app from the same HTTPS origin each time.
  ReiFold does not sync data between browsers or devices.
- `http://localhost:...`, a preview deployment and the production address each keep a
  separate workspace. Changing the origin does not copy data between them.
- From Settings → Data, export a backup from the old origin and restore it on the
  new one. Use the same workflow to move a workspace between browsers.
- If the address changes between visits, the workspace appears to reset because the
  browser is reading a different origin.
- HTTPS also enables the browser features the app relies on and avoids mixed-content
  restrictions.

A task link opens a stable task ID in a workspace already available on that browser.
The link does not transfer task data. Share a backup separately when moving data.

## Workspace storage

ReiFold starts with the local workspace. It keeps edits in your current browser
and can import or export files from **Settings → Data**. The CLI works with
workspace files independently of the browser and Supabase.

If Supabase is configured, choose **Settings → Data → Use Supabase workspace**
and sign in with an account provisioned by the site's administrator. The
selected cloud workspace reopens when you reload that tab. On another device,
choose Supabase mode and sign in to the same ReiFold account.

Local and cloud workspaces are separate. To copy data between them, export a
JSON backup in one mode, switch modes, then choose **Import** to merge tasks
or **Restore** to replace the current workspace with the complete backup.
If someone saved a newer cloud copy, reload it from Data settings before
retrying your edit.

## Publish to GitHub Pages

Set the Pages publishing source to **GitHub Actions**. The ReiFold workflow runs
the workspace tests and publishes only the browser app files from `main`. The
CLI, test files, and optional private workspace snapshot are excluded from the
site.

For optional Supabase mode, apply the SQL in `supabase/migrations/` to your
ReiFold Supabase project and provision users under **Authentication → Users**.
In GitHub's repository Actions variables, set `REIFOLD_SUPABASE_URL` and
`REIFOLD_SUPABASE_PUBLISHABLE_KEY`. These values are included in the public
site. Use the publishable key; the browser never needs a secret or service-role
key. Omit both variables for a local-only deployment.

## Use the CLI

The CLI reads, validates and edits the same workspace file. It needs Node.js 18 or newer
and nothing else.

```sh
node app/cli.cjs help
```

Commands:

| Command | Purpose |
| --- | --- |
| `init` | Create an empty workspace file |
| `list` | List tasks, with `--status`, `--workstream` and `--all` filters |
| `inspect <id>` | Show one task and its related measurement and cost records |
| `validate` | Check a workspace file against the schema |
| `import <file>` | Preview or apply a task, measurement, CSV, TSV or Markdown import |
| `create` | Add a task |
| `edit <id>` | Change task fields |
| `move <id> --status <status>` | Move a task between lanes, optionally `--before <id>` |
| `archive <id>` | Archive a task, or restore it with `--unarchive` |
| `settings` | Change workspace preferences or the project name |
| `rename-workstream <old> --to <new>` | Rename a workstream across every task |
| `export` | Write the active tasks as CSV |

The default workspace file is `reifold-workspace.json` in the current directory. Pass
`--file <path>` to use another file.

### Preview first, write on purpose

Every command that changes the workspace is a dry run by default. It prints the planned
revision and the resulting change, and writes nothing. To save:

- `--apply --out <file>` writes a new file and leaves the source untouched.
- `--apply --in-place` rewrites the source file after an explicit request. Do not combine
  it with a different `--out`; the command rejects that ambiguity.
- An existing output file is only replaced when `--force` is also given.
- A new output is written to a unique temporary file and published with an exclusive hard
  link. If the target appeared in the meantime, the write fails and the temporary file is
  removed, so a concurrent run cannot silently replace a file that was not protected by
  `--force`.
- An in-place write re-reads the source first and refuses if it changed after the command
  read it. This is a conflict check, not a lock: it narrows the race but cannot serialize
  writers that start at the same instant.
- `init` only replaces an existing file when `--force` is passed explicitly.

```sh
node app/cli.cjs init --out board.json --project "My project"
node app/cli.cjs list --file board.json --status progress
node app/cli.cjs inspect ABC-12 --file board.json
node app/cli.cjs create --id ABC-13 --title "Smoke test" --status todo \
  --file board.json --apply --out next.json
node app/cli.cjs move ABC-13 --status done --file next.json --apply --out next-2.json
node app/cli.cjs archive ABC-13 --file next-2.json --apply --in-place
node app/cli.cjs rename-workstream Design --to Product --file board.json --apply --out next.json
```

Statuses are `progress`, `todo`, `blocked`, `deferred` and `done`. `in-progress` and
`completed` are accepted as aliases.

### JSON output and exit codes

Add `--json` to any command for one machine-readable object on stdout. Failures keep the
same shape, so scripts can branch on the exit code:

- `0` success.
- `1` workspace, validation or file error.
- `2` usage error: unknown command or option, missing argument, or a missing write
  target.

```json
{ "ok": false, "command": "list", "errors": ["Cannot read board.json: file not found."] }
```

### Import and export

`import` accepts task and measurement templates in JSON, CSV, TSV and Markdown, and
merges them by task ID. Use `--mode restore` with a full workspace backup to replace the
document. `export` writes the active (non-archived) tasks as CSV, either to stdout or to
`--out <file>`.

The canonical shape of a full backup is described by `app/workspace.schema.json`.
`--mode restore` expects a document with the complete workspace fields, and `validate`
checks a file against the same workspace rules the app and CLI use.

## Tests

The model and CLI suites use Node's built-in test runner and run in CI:

```sh
node --test app/tests/*.test.cjs
```

No build step is required.
