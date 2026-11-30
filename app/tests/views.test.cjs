const test = require('node:test');
const assert = require('node:assert/strict');
const { createWorkspace } = require('../model.js');
const { renderInsights, renderActivity, renderSettings } = require('../views.js');

test('shows workstream drill-downs and escapes their labels and identifiers', () => {
  const workspace = createWorkspace({ tasks: [
    { id: 'A-1', title: 'Write tests', workstream: 'Tools <web>', status: 'progress' },
  ] });
  const content = renderInsights(workspace, 'overview');
  assert.match(content, /data-insight-workstream="Tools &lt;web&gt;"/);
  assert.match(content, /data-insight-status="progress"/);
  assert.doesNotMatch(content, /Tools <web>/);
});

test('keeps exact measurement values and units visible without inventing missing dates', () => {
  const workspace = createWorkspace({
    measurements: [{ id: 'M-1', label: 'First paint', n: 3, median: 14.25, unit: 'ms', measured_at: '' }],
  });
  const content = renderInsights(workspace, 'measurements');
  assert.match(content, /14\.25 ms/);
  assert.match(content, /First paint/);
  assert.doesNotMatch(content, /Recorded /);
});

test('renders empty and populated activity using actual records', () => {
  const empty = renderActivity(createWorkspace());
  assert.match(empty, /No (?:workspace )?(?:activity|changes)/i);
  const content = renderActivity(createWorkspace({ history: [
    { id: 'A-1', title: 'Verify <result>', type: 'move', from: 'todo', to: 'done' },
  ] }));
  assert.match(content, /Verify &lt;result&gt;/);
  assert.doesNotMatch(content, /Verify <result>/);
});

test('settings expose validated data entry and a full backup action', () => {
  const workspace = createWorkspace({ preferences: { theme: 'dark' } });
  assert.match(renderSettings(workspace, 'appearance'), /name="theme"/);
  assert.match(renderSettings(workspace, 'appearance'), /value="dark" selected/);
  const content = renderSettings(workspace, 'data');
  for (const action of ['import', 'export-json', 'export-csv', 'restore']) {
    assert.match(content, new RegExp(`data-action="${action}"`));
  }
});

test('data settings reflect where the active workspace is saved', () => {
  const workspace = createWorkspace();
  assert.match(renderSettings(workspace, 'data'), /stays in this browser/);
  assert.match(renderSettings(workspace, 'data', undefined, undefined, true), /saved to your Supabase account/);
});
