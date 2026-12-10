# ReiFold

ReiFold is a workspace for planning and finishing work. Capture tasks, shape a
workflow that fits each project, and see what needs attention without forcing
every project into the same layout.

One task record can appear as a list, a board or another view. Personal data
stays on the device.

## What is here

| Path | Contents |
| --- | --- |
| `app/` | Browser prototype, live at <https://sheikhti1205.github.io/reifold/> |
| `docs/` | Product, architecture and roadmap pages |
| `supabase/` | Database migration for the optional cloud mode of the prototype |
| `android/` | Native Android application |

The browser prototype is a demo and a reference. The product is the Android app,
written in Kotlin with Jetpack Compose.

## Run the prototype

Serve `app/` over HTTP and open `index.html`:

```sh
python -m http.server 8080 --directory app
```

Then open <http://localhost:8080/>. There is no build step and no runtime
dependency. `app/README.md` covers the command line tool, backups and the
optional cloud mode.

## Documentation

- [`docs/PRODUCT.md`](docs/PRODUCT.md): what ReiFold is, who it is for, and what
  the first release includes.
- [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md): local-first architecture, data
  model and view contract.
- [`docs/DESIGN.md`](docs/DESIGN.md): colour, type, shape and component rules.
- [`docs/CONTENT.md`](docs/CONTENT.md): interface copy rules and the checks that
  enforce them.
- [`docs/ROADMAP.md`](docs/ROADMAP.md): phases, scope and completion gates.
- [`DECISION_LOG.md`](DECISION_LOG.md) and [`CHANGELOG.md`](CHANGELOG.md):
  decisions and changes.

## Status

Pre-release. The specification is complete, the browser prototype is deployed,
and the Android application is in development.

## Licence

Apache License 2.0. See [`LICENSE`](LICENSE).
