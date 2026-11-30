const test = require('node:test');
const assert = require('node:assert/strict');
const { readFileSync } = require('node:fs');
const { join } = require('node:path');
const { createWorkspace } = require('../model.js');
const { renderInsights, renderActivity, renderSettings } = require('../views.js');

const rules = JSON.parse(readFileSync(join(__dirname, '../../scripts/copy-rules.json'), 'utf8'));

const hits = (text, list) => list.filter(({ pattern }) => new RegExp(pattern, 'i').test(text));

// The rendered HTML, reduced to the words a person actually reads.
function visibleText(html) {
  return html
    .replace(/<(script|style)[\s\S]*?<\/\1>/gi, ' ')
    .replace(/<[^>]+>/g, ' ')
    .replace(/&amp;/g, '&')
    .replace(/&lt;/g, '<')
    .replace(/&gt;/g, '>')
    .replace(/&quot;/g, '"')
    .replace(/&#39;/g, "'")
    .replace(/\s+/g, ' ')
    .trim();
}

function screens(workspace) {
  const rendered = {
    'insights overview': renderInsights(workspace, 'overview'),
    'insights measurements': renderInsights(workspace, 'measurements'),
    'insights release gate': renderInsights(workspace, 'gate'),
    activity: renderActivity(workspace),
    'settings appearance': renderSettings(workspace, 'appearance'),
    'settings workspace': renderSettings(workspace, 'workspace'),
    'settings data': renderSettings(workspace, 'data'),
    'settings data (cloud)': renderSettings(workspace, 'data', undefined, undefined, true),
  };
  return Object.fromEntries(Object.entries(rendered).map(([name, html]) => [name, visibleText(html)]));
}

const empty = screens(createWorkspace());

test('no screen shows an em dash, an en dash or marketing wording', () => {
  for (const [name, text] of Object.entries(empty)) {
    assert.ok(!text.includes('\u2014'), `${name} contains an em dash`);
    assert.ok(!text.includes('\u2013'), `${name} contains an en dash`);
    assert.deepEqual(hits(text, rules.banned), [], `${name} contains marketing wording`);
  }
});

test('no screen shows data-model or implementation terms', () => {
  for (const [name, text] of Object.entries(empty)) {
    assert.deepEqual(hits(text, rules.jargon), [], `${name} contains implementation terms`);
  }
});

test('no screen shows filler text or a broken value', () => {
  for (const [name, text] of Object.entries(empty)) {
    assert.deepEqual(hits(text, rules.placeholder), [], `${name} contains filler text`);
    for (const broken of ['undefined', 'NaN', '[object Object]']) {
      assert.ok(!text.includes(broken), `${name} renders ${broken}`);
    }
  }
});

test('empty screens say what the screen holds and what to do next', () => {
  assert.match(empty['insights measurements'], /No measurement records yet\. Import a measurements file/);
  assert.match(empty['insights release gate'], /No release gate records are loaded/);
  assert.match(empty.activity, /No changes yet\./);
  assert.match(empty['settings data'], /stays in this browser/);
});

test('an activity row without a task names that plainly', () => {
  const workspace = createWorkspace({ history: [{ type: 'settings' }] });
  const text = visibleText(renderActivity(workspace));
  assert.match(text, /1 change\./);
  assert.match(text, /No task/);
  assert.doesNotMatch(text, /Not applicable/);
});
