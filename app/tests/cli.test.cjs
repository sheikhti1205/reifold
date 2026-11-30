const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const { spawnSync } = require('node:child_process');
const model = require('../model.js');
const { run } = require('../cli.cjs');

const CLI = path.join(__dirname, '..', 'cli.cjs');

function sandbox(t) {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'reifold-cli-'));
  t.after(() => fs.rmSync(dir, { recursive: true, force: true }));
  const out = [];
  const err = [];
  function call(...argv) {
    out.length = 0;
    err.length = 0;
    const code = run(argv, {
      model,
      cwd: dir,
      stdout: text => out.push(text),
      stderr: text => err.push(text),
    });
    return { code, stdout: out.join(''), stderr: err.join('') };
  }
  const file = name => path.join(dir, name);
  const write = (name, value) => fs.writeFileSync(file(name), typeof value === 'string' ? value : JSON.stringify(value, null, 2));
  const read = name => fs.readFileSync(file(name), 'utf8');
  const readJson = name => JSON.parse(read(name));
  function seed(name = 'ws.json', extra = {}) {
    const workspace = model.createWorkspace({ project: 'Sandbox', ...extra });
    write(name, workspace);
    return workspace;
  }
  return { dir, call, file, write, read, readJson, seed };
}

test('help prints usage and succeeds', t => {
  const s = sandbox(t);
  const result = s.call('help');
  assert.equal(result.code, 0);
  assert.match(result.stdout, /Usage:/);
  assert.match(result.stdout, /node app\/cli\.cjs/);
});

test('unknown commands and options fail as usage errors', t => {
  const s = sandbox(t);
  let result = s.call('frobnicate');
  assert.equal(result.code, 2);
  assert.match(result.stderr, /Unknown command: frobnicate/);

  result = s.call('list', '--bogus', 'value');
  assert.equal(result.code, 2);
  assert.match(result.stderr, /Unknown option --bogus/);

  result = s.call('move');
  assert.equal(result.code, 2);
  assert.match(result.stderr, /move needs one argument/);
});

test('init writes a valid workspace and refuses to replace one without --force', t => {
  const s = sandbox(t);
  let result = s.call('init', '--out', 'board.json', '--project', 'Launch', '--json');
  assert.equal(result.code, 0);
  const body = JSON.parse(result.stdout);
  assert.equal(body.ok, true);
  assert.equal(body.applied, true);
  const workspace = s.readJson('board.json');
  assert.equal(workspace.schema_version, 1);
  assert.equal(workspace.project, 'Launch');
  assert.equal(workspace.revision, 0);
  assert.deepEqual(workspace.tasks, []);

  result = s.call('init', '--out', 'board.json');
  assert.equal(result.code, 1);
  assert.match(result.stderr, /already exists/);
  assert.equal(s.readJson('board.json').project, 'Launch');

  result = s.call('init', '--out', 'board.json', '--force');
  assert.equal(result.code, 0);
});

test('list filters by status and hides archived tasks unless --all', t => {
  const s = sandbox(t);
  s.seed('ws.json', {
    tasks: [
      { id: 'A-1', title: 'Alpha', status: 'todo', priority: 'p1' },
      { id: 'A-2', title: 'Beta', status: 'done', archived: true },
      { id: 'A-3', title: 'Gamma', status: 'blocked' },
    ],
  });

  const active = JSON.parse(s.call('list', '--file', 'ws.json', '--json').stdout);
  assert.deepEqual(active.tasks.map(task => task.id), ['A-1', 'A-3']);
  assert.equal(active.count, 2);
  assert.equal(active.tasks[0].archived, false);

  const done = JSON.parse(s.call('list', '--file', 'ws.json', '--status', 'completed', '--all', '--json').stdout);
  assert.deepEqual(done.tasks.map(task => task.id), ['A-2']);
  assert.equal(done.tasks[0].archived, true);

  const text = s.call('list', '--file', 'ws.json');
  assert.match(text.stdout, /^ID\tSTATUS\tPRIORITY\tSIZE\tTITLE/);
  assert.match(text.stdout, /A-1/);

  const invalid = s.call('list', '--file', 'ws.json', '--status', 'nope');
  assert.equal(invalid.code, 2);
  assert.match(invalid.stderr, /Unknown status: nope/);
});

test('inspect shows one task with related records and fails clearly when missing', t => {
  const s = sandbox(t);
  s.seed('ws.json', {
    tasks: [{ id: 'LAT-1', title: 'Send cost', status: 'done', evidence: 'numbers' }],
    measurements: [{ id: 'M-1', label: 'Latency', source_ref: 'LAT-1' }],
    costs: [{ id: 'C-1', label: '1 item', source_ref: 'LAT-1' }],
  });

  const ok = s.call('inspect', 'LAT-1', '--file', 'ws.json', '--json');
  assert.equal(ok.code, 0);
  const body = JSON.parse(ok.stdout);
  assert.equal(body.task.id, 'LAT-1');
  assert.equal(body.related.measurements[0].id, 'M-1');
  assert.equal(body.related.costs[0].id, 'C-1');

  const missing = s.call('inspect', 'NOPE', '--file', 'ws.json');
  assert.equal(missing.code, 1);
  assert.match(missing.stderr, /Task NOPE was not found/);
});

test('validate accepts a workspace and reports broken files', t => {
  const s = sandbox(t);
  s.seed('ws.json');

  let result = s.call('validate', '--file', 'ws.json', '--json');
  assert.equal(result.code, 0);
  assert.equal(JSON.parse(result.stdout).valid, true);

  s.write('broken.json', '{ not json');
  result = s.call('validate', '--file', 'broken.json', '--json');
  assert.equal(result.code, 1);
  const body = JSON.parse(result.stdout);
  assert.equal(body.valid, false);
  assert.match(body.errors[0], /invalid JSON/);

  s.write('v2.json', JSON.stringify({ schema_version: 2, tasks: [] }));
  result = s.call('validate', '--file', 'v2.json');
  assert.equal(result.code, 1);
  assert.match(result.stderr, /Unsupported workspace schema version/);
});

test('import previews without writing, then writes only to an explicit new file', t => {
  const s = sandbox(t);
  s.seed('ws.json', { tasks: [{ id: 'A-1', title: 'Existing', status: 'todo' }] });
  s.write('incoming.json', {
    tasks: [
      { id: 'A-1', title: 'Existing', status: 'done' },
      { id: 'A-2', title: 'New task', status: 'todo' },
    ],
  });
  const before = s.read('ws.json');

  let result = s.call('import', 'incoming.json', '--file', 'ws.json', '--json');
  assert.equal(result.code, 0);
  const body = JSON.parse(result.stdout);
  assert.equal(body.applied, false);
  assert.equal(body.dryRun, true);
  assert.equal(body.added, 1);
  assert.equal(body.updated, 1);
  assert.match(body.warnings.join('\n'), /A-1: status changes from todo to done/);
  assert.equal(s.read('ws.json'), before);
  assert.equal(fs.existsSync(s.file('next.json')), false);

  result = s.call('import', 'incoming.json', '--file', 'ws.json', '--apply');
  assert.equal(result.code, 2);
  assert.match(result.stderr, /--out/);
  assert.equal(fs.existsSync(s.file('next.json')), false);

  result = s.call('import', 'incoming.json', '--file', 'ws.json', '--apply', '--out', 'next.json', '--json');
  assert.equal(result.code, 0);
  const applied = JSON.parse(result.stdout);
  assert.equal(applied.applied, true);
  assert.equal(applied.revision.to, applied.revision.from + 1);
  assert.deepEqual(JSON.parse(s.read('next.json')).tasks.map(task => task.id), ['A-1', 'A-2']);
  assert.equal(s.read('ws.json'), before);

  s.write('more.csv', 'id,title,status\nC-1,From CSV,todo\n');
  result = s.call('import', 'more.csv', '--file', 'ws.json', '--json');
  assert.equal(result.code, 0);
  assert.equal(JSON.parse(result.stdout).added, 1);
});

test('create is a dry run by default and writes a new revision only with --apply', t => {
  const s = sandbox(t);
  s.seed('ws.json');
  const before = s.read('ws.json');

  let result = s.call('create', '--id', 'NEW-1', '--title', 'New task', '--status', 'in progress', '--file', 'ws.json', '--json');
  assert.equal(result.code, 0);
  const body = JSON.parse(result.stdout);
  assert.equal(body.applied, false);
  assert.equal(body.revision.to, 1);
  assert.equal(body.workspace.tasks[0].status, 'progress');
  assert.equal(s.read('ws.json'), before);

  result = s.call('create', '--id', 'NEW-1', '--title', 'New task', '--status', 'progress', '--file', 'ws.json', '--apply', '--out', 'next.json', '--json');
  assert.equal(result.code, 0);
  const applied = JSON.parse(result.stdout);
  assert.equal(applied.change.id, 'NEW-1');
  assert.equal(JSON.parse(s.read('next.json')).tasks[0].id, 'NEW-1');
  assert.deepEqual(fs.readdirSync(s.dir).filter(name => name.endsWith('.tmp')), []);

  result = s.call('create', '--id', 'NEW-1', '--title', 'Duplicate', '--file', 'next.json', '--json');
  assert.equal(result.code, 1);
  const duplicate = JSON.parse(result.stdout);
  assert.equal(duplicate.ok, false);
  assert.match(duplicate.errors[0], /already exists/);
  assert.equal(result.stderr, '');

  result = s.call('create', '--title', 'No id', '--file', 'ws.json');
  assert.equal(result.code, 2);
  assert.match(result.stderr, /create needs --id/);
});

test('refuses to replace the source or an unrelated existing file without explicit flags', t => {
  const s = sandbox(t);
  s.seed('ws.json', { tasks: [{ id: 'A-1', title: 'Existing', status: 'todo' }] });
  const before = s.read('ws.json');

  let result = s.call('edit', 'A-1', '--title', 'Changed', '--file', 'ws.json', '--apply', '--out', 'ws.json');
  assert.equal(result.code, 1);
  assert.match(result.stderr, /--in-place/);
  assert.equal(s.read('ws.json'), before);

  result = s.call('edit', 'A-1', '--title', 'Elsewhere', '--file', 'ws.json', '--apply', '--in-place', '--out', 'elsewhere.json');
  assert.equal(result.code, 2);
  assert.match(result.stderr, /--in-place rewrites the source file/);
  assert.equal(fs.existsSync(s.file('elsewhere.json')), false);

  result = s.call('edit', 'A-1', '--title', 'Changed', '--file', 'ws.json', '--apply', '--in-place');
  assert.equal(result.code, 0);
  assert.equal(JSON.parse(s.read('ws.json')).tasks[0].title, 'Changed');

  s.write('other.json', '{"sentinel":true}');
  result = s.call('create', '--id', 'A-2', '--title', 'Second', '--file', 'ws.json', '--apply', '--out', 'other.json');
  assert.equal(result.code, 1);
  assert.match(result.stderr, /already exists/);
  assert.equal(s.read('other.json'), '{"sentinel":true}');

  result = s.call('create', '--id', 'A-2', '--title', 'Second', '--file', 'ws.json', '--apply', '--out', 'other.json', '--force');
  assert.equal(result.code, 0);
  assert.equal(JSON.parse(s.read('other.json')).tasks.length, 2);
});

test('an in-place write refuses when the source changed after it was read', t => {
  const s = sandbox(t);
  s.seed('ws.json', { tasks: [{ id: 'A', title: 'A', status: 'todo' }] });
  const racing = {
    ...model,
    applyCommand(workspace, command) {
      fs.writeFileSync(s.file('ws.json'), s.read('ws.json') + ' ');
      return model.applyCommand(workspace, command);
    },
  };
  const out = [];
  const err = [];
  const code = run(['edit', 'A', '--title', 'Changed', '--file', 'ws.json', '--apply', '--in-place'], {
    model: racing,
    cwd: s.dir,
    stdout: text => out.push(text),
    stderr: text => err.push(text),
  });
  assert.equal(code, 1);
  assert.match(err.join(''), /changed while this command was running/);
  assert.match(s.read('ws.json'), / \s*$/);
});

test('edit rejects status changes and requires at least one field', t => {
  const s = sandbox(t);
  s.seed('ws.json', { tasks: [{ id: 'A-1', title: 'Existing', status: 'todo' }] });

  let result = s.call('edit', 'A-1', '--status', 'done', '--file', 'ws.json');
  assert.equal(result.code, 2);
  assert.match(result.stderr, /Unknown option --status/);

  result = s.call('edit', 'A-1', '--file', 'ws.json');
  assert.equal(result.code, 2);
  assert.match(result.stderr, /at least one field/);

  result = s.call('edit', 'A-1', '--next-action', 'Read the diff', '--file', 'ws.json', '--json');
  assert.equal(result.code, 0);
  assert.equal(JSON.parse(result.stdout).workspace.tasks[0].next_action, 'Read the diff');
});

test('move changes lanes, supports before placement, and rejects a mismatched destination', t => {
  const s = sandbox(t);
  s.seed('ws.json', {
    tasks: [
      { id: 'A', title: 'Active', status: 'progress' },
      { id: 'B', title: 'Queued one', status: 'todo' },
      { id: 'C', title: 'Queued two', status: 'todo' },
    ],
  });

  let result = s.call('move', 'A', '--status', 'todo', '--before', 'C', '--file', 'ws.json', '--apply', '--out', 'next.json', '--json');
  assert.equal(result.code, 0);
  const body = JSON.parse(result.stdout);
  assert.deepEqual(body.change, { type: 'move', id: 'A', from: 'progress', to: 'todo', beforeId: 'C' });
  const next = JSON.parse(s.read('next.json'));
  assert.deepEqual(next.tasks.filter(task => task.status === 'todo').map(task => task.id), ['B', 'A', 'C']);

  result = s.call('move', 'A', '--status', 'done', '--before', 'C', '--file', 'ws.json');
  assert.equal(result.code, 1);
  assert.match(result.stderr, /destination lane/);

  result = s.call('move', 'A', '--file', 'ws.json');
  assert.equal(result.code, 2);
  assert.match(result.stderr, /move needs --status/);
});

test('archive only toggles when the request matches the current state', t => {
  const s = sandbox(t);
  s.seed('ws.json', { tasks: [{ id: 'A', title: 'A', status: 'todo' }] });

  let result = s.call('archive', 'A', '--unarchive', '--file', 'ws.json');
  assert.equal(result.code, 1);
  assert.match(result.stderr, /not archived/);

  result = s.call('archive', 'A', '--file', 'ws.json', '--apply', '--out', 'arch.json', '--json');
  assert.equal(result.code, 0);
  assert.deepEqual(JSON.parse(result.stdout).change, { type: 'archive', id: 'A' });
  assert.equal(JSON.parse(s.read('arch.json')).tasks[0].archived, true);

  result = s.call('archive', 'A', '--file', 'arch.json');
  assert.equal(result.code, 1);
  assert.match(result.stderr, /already archived/);

  result = s.call('archive', 'A', '--file', 'arch.json', '--unarchive', '--apply', '--out', 'restored.json', '--json');
  assert.equal(result.code, 0);
  assert.deepEqual(JSON.parse(result.stdout).change, { type: 'unarchive', id: 'A' });
  assert.equal(JSON.parse(s.read('restored.json')).tasks[0].archived, undefined);
});

test('rename-workstream previews and applies a rename everywhere', t => {
  const s = sandbox(t);
  s.seed('ws.json', {
    tasks: [
      { id: 'A', title: 'A', status: 'todo', workstream: 'Design' },
      { id: 'B', title: 'B', status: 'todo', workstream: 'Design' },
      { id: 'C', title: 'C', status: 'todo', workstream: 'Build' },
    ],
  });
  const before = s.read('ws.json');

  let result = s.call('rename-workstream', 'Design', '--to', 'Product', '--file', 'ws.json', '--json');
  assert.equal(result.code, 0);
  const body = JSON.parse(result.stdout);
  assert.equal(body.applied, false);
  assert.deepEqual(body.change, { type: 'rename-workstream', from: 'Design', to: 'Product', tasks: 2 });
  assert.deepEqual(body.workspace.tasks.map(task => task.workstream), ['Product', 'Product', 'Build']);
  assert.equal(s.read('ws.json'), before);

  result = s.call('rename-workstream', 'Design', '--to', 'Product', '--file', 'ws.json', '--apply', '--out', 'next.json');
  assert.equal(result.code, 0);
  assert.deepEqual(JSON.parse(s.read('next.json')).tasks.map(task => task.workstream), ['Product', 'Product', 'Build']);

  result = s.call('rename-workstream', 'Design', '--to', 'Build', '--file', 'ws.json');
  assert.equal(result.code, 1);
  assert.match(result.stderr, /already exists/);

  result = s.call('rename-workstream', 'Design', '--to', 'Design', '--file', 'ws.json');
  assert.equal(result.code, 1);
  assert.match(result.stderr, /different name/);

  result = s.call('rename-workstream', 'Design', '--file', 'ws.json');
  assert.equal(result.code, 2);
  assert.match(result.stderr, /rename-workstream needs --to/);

  result = s.call('rename-workstream', 'Missing', '--to', 'Other', '--file', 'ws.json');
  assert.equal(result.code, 1);
  assert.match(result.stderr, /was not found/);
});

test('settings validates preferences and requires a change', t => {
  const s = sandbox(t);
  s.seed('ws.json');

  let result = s.call('settings', '--theme', 'dark', '--project', 'Renamed', '--file', 'ws.json', '--apply', '--out', 'next.json', '--json');
  assert.equal(result.code, 0);
  const next = JSON.parse(s.read('next.json'));
  assert.equal(next.project, 'Renamed');
  assert.equal(next.preferences.theme, 'dark');
  assert.equal(next.preferences.accent, 'iris');

  result = s.call('settings', '--theme', 'neon', '--file', 'ws.json');
  assert.equal(result.code, 1);
  assert.match(result.stderr, /Unknown theme preference/);

  result = s.call('settings', '--file', 'ws.json');
  assert.equal(result.code, 2);
  assert.match(result.stderr, /at least one/);
});

test('export writes CSV to stdout or a file and never over the workspace', t => {
  const s = sandbox(t);
  s.seed('ws.json', {
    tasks: [
      { id: 'A-1', title: 'A, "quoted"', status: 'todo' },
      { id: 'A-2', title: 'Archived', status: 'done', archived: true },
    ],
  });

  let result = s.call('export', '--file', 'ws.json');
  assert.equal(result.code, 0);
  assert.match(result.stdout, /^id,title,status/);
  assert.match(result.stdout, /A-1/);
  assert.doesNotMatch(result.stdout, /A-2/);

  result = s.call('export', '--file', 'ws.json', '--json');
  assert.equal(result.code, 0);
  const body = JSON.parse(result.stdout);
  assert.equal(body.ok, true);
  assert.equal(body.count, 1);
  assert.match(body.csv, /"A, ""quoted"""/);

  result = s.call('export', '--file', 'ws.json', '--out', 'tasks.csv');
  assert.equal(result.code, 0);
  assert.match(s.read('tasks.csv'), /A-1/);

  result = s.call('export', '--file', 'ws.json', '--out', 'ws.json');
  assert.equal(result.code, 1);
  assert.match(result.stderr, /over the workspace file/);

  s.write('tasks.csv', 'old');
  result = s.call('export', '--file', 'ws.json', '--out', 'tasks.csv');
  assert.equal(result.code, 1);
  assert.match(result.stderr, /already exists/);
  assert.equal(s.read('tasks.csv'), 'old');
});

test('--json turns failures into machine-readable objects', t => {
  const s = sandbox(t);

  let result = s.call('frobnicate', '--json');
  assert.equal(result.code, 2);
  const unknown = JSON.parse(result.stdout);
  assert.equal(unknown.ok, false);
  assert.equal(unknown.command, 'frobnicate');
  assert.match(unknown.errors[0], /Unknown command/);

  result = s.call('list', '--file', 'missing.json', '--json');
  assert.equal(result.code, 1);
  const missing = JSON.parse(result.stdout);
  assert.equal(missing.ok, false);
  assert.match(missing.errors[0], /file not found/);
});

test('the executable entry point prints help without a workspace', () => {
  const result = spawnSync(process.execPath, [CLI, 'help'], { encoding: 'utf8' });
  assert.equal(result.status, 0, result.stderr);
  assert.match(result.stdout, /Usage:/);
});
