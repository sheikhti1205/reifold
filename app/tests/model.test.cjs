const test = require('node:test');
const assert = require('node:assert/strict');
const { STATUSES, createWorkspace, previewImport, exportCSV, applyCommand } = require('../model.js');

test('keeps Completed last and folds marked historical records into the current task', () => {
  const current = { id: 'D-1', title: 'Delivered', status: 'done' };
  const historical = { id: 'D-1', title: 'Working', status: 'progress', duplicate: true };
  const workspace = createWorkspace({ tasks: [historical, current] });
  assert.equal(STATUSES.at(-1).id, 'done');
  assert.equal(workspace.tasks.length, 1);
  assert.equal(workspace.tasks[0].title, 'Delivered');
  assert.equal(workspace.tasks[0].history[0].title, 'Working');
});

test('rejects an invalid mixed import without committing a valid row', () => {
  const workspace = createWorkspace();
  const preview = previewImport('tasks.csv', 'id,title,status\nT-1,Valid,todo\nT-2,Broken,nope', workspace);
  assert.equal(preview.workspace, null);
  assert.match(preview.errors[0], /T-2/);
  assert.equal(workspace.tasks.length, 0);
});

test('round-trips quoted and multiline CSV content', () => {
  const task = { id: 'T-1', title: 'A, "title"', evidence: 'First\nSecond', status: 'todo' };
  const original = createWorkspace({ tasks: [task] });
  const preview = previewImport('tasks.csv', exportCSV(original), createWorkspace());
  assert.deepEqual(preview.errors, []);
  assert.equal(preview.workspace.tasks[0].title, task.title);
  assert.equal(preview.workspace.tasks[0].evidence, task.evidence);
});

test('merges a sparse task file without clearing unlisted fields', () => {
  const workspace = createWorkspace({ tasks: [{ id: 'T-1', title: 'Before', status: 'progress',
    workstream: 'Client', evidence: 'Verified in Chrome' }] });
  const preview = previewImport('tasks.csv', 'id,title\nT-1,After', workspace);
  assert.deepEqual(preview.errors, []);
  assert.equal(preview.workspace.tasks[0].status, 'progress');
  assert.equal(preview.workspace.tasks[0].workstream, 'Client');
  assert.equal(preview.workspace.tasks[0].evidence, 'Verified in Chrome');
  assert.equal(preview.workspace.tasks[0].title, 'After');
});

test('imports Markdown checklists with workstream and category headings', () => {
  const preview = previewImport('tasks.md', '## Device\n### Validation\n- [x] T-1 | Verify', createWorkspace());
  assert.equal(preview.workspace.tasks[0].status, 'done');
  assert.equal(preview.workspace.tasks[0].workstream, 'Device');
  assert.equal(preview.workspace.tasks[0].category, 'Validation');
});

test('imports both row types from the v3 measurement template', () => {
  const csv = 'id,label,kind,n,min,median,max,target,unit,build,measured_at,conditions,batch_size,value,source_ref\n'
    + 'M-1,Latency,latency,2,10,15,20,,ms,,,,,,\n'
    + 'C-1,Batch,,,,,,,ms,,,,10,9.25,M-1';
  const preview = previewImport('measurements.csv', csv, createWorkspace());
  assert.deepEqual(preview.errors, []);
  assert.equal(preview.workspace.measurements[0].median, 15);
  assert.equal(preview.workspace.costs[0].value, 9.25);
  assert.equal(preview.workspace.measurements[0].target, null);
});

test('imports a v3 schema 2 workspace and directs legacy restores to import', () => {
  const legacy = JSON.stringify({ schema_version: 2, project: 'Imported', tasks: [
    { id: 'A-1', title: 'Done', status: 'done' },
    { id: 'A-1', title: 'Earlier', status: 'progress', duplicate: true },
  ], send_cost_points: [{ id: 'C1', label: 'Batch', value: 9 }],
  activity_history: [{ type: 'move', id: 'A-1' }] });
  const workspace = createWorkspace();
  const preview = previewImport('legacy.json', legacy, workspace);
  assert.deepEqual(preview.errors, []);
  assert.equal(preview.workspace.tasks.length, 1);
  assert.equal(preview.workspace.tasks[0].history[0].title, 'Earlier');
  assert.equal(preview.workspace.costs[0].value, 9);
  assert.equal(preview.workspace.history[0].id, 'A-1');
  assert.match(previewImport('legacy.json', legacy, workspace, 'restore').errors[0], /Use Import/);
});

test('blank CSV cells preserve existing values and allow a populated alias', () => {
  const workspace = createWorkspace({ tasks: [{ id: 'T-1', title: 'Keep', evidence: 'Verified' }] });
  const preview = previewImport('tasks.csv', 'id,title,workstream,area,evidence\nT-1,Keep,,Client,', workspace);
  assert.equal(preview.workspace.tasks[0].workstream, 'Client');
  assert.equal(preview.workspace.tasks[0].evidence, 'Verified');
});

test('CSV export neutralizes spreadsheet formulas', () => {
  const workspace = createWorkspace({ tasks: [{ id: 'T-1', title: '=1+1' }] });
  assert.match(exportCSV(workspace), /"'=1\+1"/);
});

test('restores project settings, history, and measurement data from a backup', () => {
  const workspace = applyCommand(createWorkspace({
    project: 'A project', measurements: [{ id: 'M-1', label: 'First', min: 10 }],
  }), { type: 'settings', preferences: { theme: 'dark', rail: 'collapsed' } });
  const preview = previewImport('backup.json', JSON.stringify(workspace), createWorkspace(), 'restore');
  assert.deepEqual(preview.workspace.preferences, workspace.preferences);
  assert.deepEqual(preview.workspace.measurements, workspace.measurements);
  assert.deepEqual(preview.workspace.history, workspace.history);
});

test('a task-only import cannot wipe a workspace through restore', () => {
  const workspace = createWorkspace({ tasks: [{ id: 'A', title: 'Keep' }] });
  const archive = JSON.stringify({ schema_version: 1, project: 'Other', tasks: [], preferences: {} });
  const preview = previewImport('tasks.json', archive, workspace, 'restore');
  assert.equal(preview.workspace, null);
  assert.match(preview.errors[0], /complete ReiFold backup file/);
  assert.equal(workspace.tasks[0].title, 'Keep');
});

test('moves and reorders without disturbing unrelated tasks or mutating input', () => {
  const workspace = createWorkspace({ tasks: [
    { id: 'A', title: 'Active now', status: 'progress' },
    { id: 'B', title: 'First queued', status: 'todo' },
    { id: 'C', title: 'Second queued', status: 'todo' },
  ] });
  const moved = applyCommand(workspace, { type: 'move', id: 'A', status: 'todo', beforeId: 'C' });
  assert.deepEqual(moved.tasks.filter(task => task.status === 'todo').map(task => task.id), ['B', 'A', 'C']);
  assert.equal(workspace.tasks[0].status, 'progress');
  assert.equal(moved.history.at(-1).type, 'move');
  assert.throws(() => applyCommand(moved, { type: 'move', id: 'A', status: 'done', beforeId: 'C' }));
});

test('renames a workstream without changing task IDs or unrelated workstreams', () => {
  const workspace = createWorkspace({ tasks: [
    { id: 'T-1', title: 'First', workstream: 'Old' },
    { id: 'T-2', title: 'Other', workstream: 'Design' },
  ] });
  const renamed = applyCommand(workspace, { type: 'rename-workstream', from: 'Old', to: 'New' });
  assert.deepEqual(renamed.tasks.map(({ id, workstream }) => [id, workstream]), [['T-1', 'New'], ['T-2', 'Design']]);
  assert.equal(workspace.tasks[0].workstream, 'Old');
  assert.throws(() => applyCommand(workspace, { type: 'rename-workstream', from: 'Old', to: 'Design' }));
});
