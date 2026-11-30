((root, factory) => {
  const api = factory();
  if (root) root.ReifoldViews = api;
  if (typeof module === 'object' && module.exports) module.exports = api;
})(typeof window !== 'undefined' ? window : globalThis, () => {
  'use strict';

  const STATUS = [
    { id: 'progress', label: 'In Progress' },
    { id: 'todo', label: 'To Do' },
    { id: 'blocked', label: 'Blocked' },
    { id: 'deferred', label: 'Deferred' },
    { id: 'done', label: 'Completed' },
  ];
  const STATUS_LABELS = STATUS.reduce((labels, item) => {
    labels[item.id] = item.label;
    return labels;
  }, {});
  const THEMES = [['system', 'System'], ['light', 'Light'], ['dark', 'Dark']];
  const ACCENTS = [['iris', 'Iris'], ['teal', 'Teal'], ['amber', 'Amber']];
  const TEXT_SIZES = [['standard', 'Standard'], ['large', 'Large'], ['larger', 'Larger']];
  const MOTIONS = [['system', 'System'], ['reduced', 'Reduced']];
  const LAYOUTS = [['board', 'Board'], ['list', 'List']];
  const INSIGHT_TABS = [['overview', 'Overview'], ['measurements', 'Measurements'], ['gate', 'Release gate']];
  const SETTINGS_TABS = [['appearance', 'Appearance'], ['workspace', 'Workspace'], ['data', 'Data']];

  const asList = value => Array.isArray(value) ? value : [];
  const asObject = value => value && typeof value === 'object' && !Array.isArray(value) ? value : {};
  const trim = value => String(value ?? '').trim();
  const fallbackEscape = value => String(value ?? '').replace(/[&<>"']/g, character => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;',
  }[character]));
  const escaper = esc => typeof esc === 'function' ? esc : fallbackEscape;
  const iconer = icon => typeof icon === 'function' ? icon : () => '';
  const plural = (count, one, many) => `${count} ${count === 1 ? one : many}`;

  function pick(record, ...keys) {
    if (!record || typeof record !== 'object') return null;
    for (const key of keys) {
      const value = record[key];
      if (value !== undefined && value !== null && trim(value) !== '') return value;
    }
    return null;
  }

  function choice(value, options) {
    return options.some(([id]) => id === value) ? value : options[0][0];
  }

  function statusLabel(value) {
    const text = trim(value);
    return text ? STATUS_LABELS[text.toLowerCase()] || text : '';
  }

  function textValue(value) {
    return value === null || value === undefined || trim(value) === '' ? '—' : String(value);
  }

  function measured(value, unit, e) {
    if (value === null || value === undefined || trim(value) === '') return '—';
    const text = String(value);
    const suffix = trim(unit);
    return e(suffix && !text.includes(suffix) ? `${text} ${suffix}` : text);
  }

  function targetText(record) {
    const bar = pick(record, 'bar');
    if (bar !== null) return String(bar);
    const target = pick(record, 'target', 'targetValue');
    if (target === null) return '—';
    const unit = trim(pick(record, 'unit'));
    return `Target ${target}${unit ? ` ${unit}` : ''}`;
  }

  function contextText(record) {
    const parts = [];
    const build = pick(record, 'build');
    const conditions = pick(record, 'conditions');
    const measuredAt = pick(record, 'measured_at', 'measuredAt');
    if (build !== null) parts.push(String(build));
    if (conditions !== null) parts.push(String(conditions));
    if (measuredAt !== null) parts.push(`Recorded ${measuredAt}`);
    return parts.join(' · ') || '—';
  }

  function activeTasks(workspace) {
    return asList(workspace.tasks).filter(task => task && typeof task === 'object' && task.archived !== true);
  }

  function statusCounts(tasks) {
    const counts = {};
    STATUS.forEach(item => { counts[item.id] = 0; });
    tasks.forEach(task => {
      const id = trim(task.status);
      if (Object.hasOwn(counts, id)) counts[id] += 1;
    });
    return counts;
  }

  function sectionTabs(items, active, prefix, label, e) {
    return `<div class="section-tabs" role="tablist" aria-label="${e(label)}">${items.map(([id, text]) => (
      `<button type="button" role="tab" id="${prefix}-tab-${id}" aria-selected="${id === active}" tabindex="${id === active ? 0 : -1}" data-section="${id}">${e(text)}</button>`
    )).join('')}</div>`;
  }

  function tabPanel(active, prefix, html) {
    return `<div role="tabpanel" id="${prefix}-panel-${active}" aria-labelledby="${prefix}-tab-${active}">${html}</div>`;
  }

  function metricValue(label, value, note, e) {
    return `<div><strong class="metric-value">${e(String(value))}</strong><span class="metric-label">${e(label)}</span><small class="metric-note">${e(note)}</small></div>`;
  }

  function metricButton(id, label, value, note, e) {
    return `<button type="button" class="metric" data-insight-status="${e(id)}"><strong class="metric-value">${e(String(value))}</strong><span class="metric-label">${e(label)}</span><small class="metric-note">${e(note)}</small></button>`;
  }

  function overviewView(workspace, e) {
    const tasks = activeTasks(workspace);
    const archived = Math.max(0, asList(workspace.tasks).length - tasks.length);
    const counts = statusCounts(tasks);
    const total = tasks.length;
    const donePercent = total ? Math.round(counts.done / total * 100) : 0;
    const evidenceTasks = tasks.filter(task => trim(pick(task, 'evidence')) !== '');
    const evidencePercent = total ? Math.round(evidenceTasks.length / total * 100) : 0;
    const tiles = [
      metricValue('Active tasks', total, archived ? plural(archived, 'archived task', 'archived tasks') : 'None archived', e),
      metricButton('done', 'Completed', counts.done, total ? `${donePercent}% of active tasks` : 'No active tasks', e),
      metricButton('progress', 'In Progress', counts.progress, counts.progress ? 'Work under way' : 'None in progress', e),
      metricButton('todo', 'To Do', counts.todo, counts.todo ? 'Queued next' : 'None queued', e),
      metricButton('blocked', 'Blocked', counts.blocked, counts.blocked ? 'Needs attention' : 'None blocked', e),
      metricButton('deferred', 'Deferred', counts.deferred, counts.deferred ? 'Parked for later' : 'None deferred', e),
      metricValue('With evidence', evidenceTasks.length, total ? `${evidencePercent}% of active tasks` : 'No active tasks', e),
    ].join('');
    const countsNote = `Counts cover ${plural(total, 'active task record', 'active task records')}.${archived ? ` ${plural(archived, 'archived task is', 'archived tasks are')} excluded.` : ''}`;
    return `<section class="panel"><h2>Overview</h2><p class="panel-note">${e(countsNote)}</p><div class="metrics-grid">${tiles}</div></section>`
      + workstreamPanel(tasks, e)
      + evidencePanel(tasks, e);
  }

  function workstreamPanel(tasks, e) {
    const names = [...new Set(tasks.map(task => trim(pick(task, 'workstream')) || 'Unassigned'))]
      .sort((left, right) => left.localeCompare(right));
    if (!names.length) {
      return '<section class="panel"><h2>Workstreams</h2><p class="empty">No active tasks are loaded, so there are no workstreams to summarise.</p></section>';
    }
    const rows = names.map(name => {
      const subset = tasks.filter(task => (trim(pick(task, 'workstream')) || 'Unassigned') === name);
      const counts = statusCounts(subset);
      return `<tr><th scope="row"><button type="button" data-insight-workstream="${e(name)}">${e(name)}</button></th>`
        + `<td>${subset.length}</td><td>${counts.done}</td><td>${counts.progress}</td>`
        + `<td>${counts.todo}</td><td>${counts.blocked}</td><td>${counts.deferred}</td></tr>`;
    }).join('');
    return `<section class="panel"><h2>Workstreams</h2><p class="panel-note">Select a workstream name to open the board filtered to it.</p>`
      + '<div class="table-wrap"><table><caption class="sr-only">Workstreams by task status</caption><thead><tr>'
      + '<th scope="col">Workstream</th><th scope="col">Tasks</th><th scope="col">Completed</th>'
      + '<th scope="col">In progress</th><th scope="col">To do</th><th scope="col">Blocked</th><th scope="col">Deferred</th>'
      + `</tr></thead><tbody>${rows}</tbody></table></div></section>`;
  }

  function evidencePanel(tasks, e) {
    const rows = tasks
      .filter(task => trim(pick(task, 'evidence')) !== '')
      .sort((left, right) => String(pick(left, 'id') || '').localeCompare(String(pick(right, 'id') || '')));
    if (!rows.length) {
      return '<section class="panel"><h2>Evidence on record</h2><p class="empty">No active task records contain evidence yet.</p></section>';
    }
    const body = rows.map(task => {
      const id = pick(task, 'id');
      const title = pick(task, 'title') || 'Untitled task';
      const name = id ? `${e(String(id))} · ${e(String(title))}` : e(String(title));
      return `<tr><td><strong>${name}</strong></td><td>${e(String(pick(task, 'evidence') || ''))}</td></tr>`;
    }).join('');
    return `<section class="panel"><h2>Evidence on record</h2><p class="panel-note">Quoted from task records. No values are inferred.</p>`
      + '<div class="table-wrap"><table><caption class="sr-only">Evidence recorded on active tasks</caption><thead><tr>'
      + '<th scope="col">Task</th><th scope="col">Evidence</th></tr></thead>'
      + `<tbody>${body}</tbody></table></div></section>`;
  }

  function measurementsView(workspace, e) {
    const measurements = asList(workspace.measurements);
    const costs = asList(workspace.costs);
    let measurementContent;
    if (measurements.length) {
      const rows = measurements.map((record, index) => {
        const id = pick(record, 'id') || `Record ${index + 1}`;
        const label = pick(record, 'label', 'leg') || pick(record, 'kind') || 'Measurement';
        const unit = pick(record, 'unit');
        return `<tr><td><strong>${e(String(id))}</strong></td><td>${e(String(label))}</td>`
          + `<td>${e(textValue(pick(record, 'n')))}</td>`
          + `<td>${measured(pick(record, 'min', 'minValue'), unit, e)}</td>`
          + `<td>${measured(pick(record, 'median', 'medianValue'), unit, e)}</td>`
          + `<td>${measured(pick(record, 'max', 'maxValue'), unit, e)}</td>`
          + `<td>${e(targetText(record))}</td><td>${e(contextText(record))}</td></tr>`;
      }).join('');
      measurementContent = '<div class="table-wrap"><table><caption class="sr-only">Measurement records</caption><thead><tr>'
        + '<th scope="col">ID</th><th scope="col">Measurement</th><th scope="col">n</th><th scope="col">Min</th>'
        + '<th scope="col">Median</th><th scope="col">Max</th><th scope="col">Bar / target</th><th scope="col">Build and conditions</th>'
        + `</tr></thead><tbody>${rows}</tbody></table></div>`;
    } else {
      measurementContent = '<p class="empty">No measurement records are loaded. Import a measurements JSON, CSV or TSV file, or add measurement records to the workspace.</p>';
    }

    let costContent;
    if (costs.length) {
      const points = costs.slice().sort((left, right) => {
        const leftBatch = Number(pick(left, 'batch_size', 'batchSize'));
        const rightBatch = Number(pick(right, 'batch_size', 'batchSize'));
        if (Number.isFinite(leftBatch) && Number.isFinite(rightBatch) && leftBatch !== rightBatch) return leftBatch - rightBatch;
        return String(pick(left, 'id') || '').localeCompare(String(pick(right, 'id') || ''));
      });
      const rows = points.map((point, index) => {
        const id = pick(point, 'id') || `Point ${index + 1}`;
        const label = pick(point, 'label') || 'Send cost';
        const batch = pick(point, 'batch_size', 'batchSize');
        const source = pick(point, 'source_ref', 'sourceRef');
        return `<tr><td><strong>${e(String(id))}</strong></td><td>${e(String(label))}</td>`
          + `<td>${e(textValue(batch))}</td>`
          + `<td>${measured(pick(point, 'value', 'median'), pick(point, 'unit'), e)}</td>`
          + `<td>${e(textValue(source))}</td></tr>`;
      }).join('');
      costContent = '<div class="table-wrap"><table><caption class="sr-only">Send-cost points by batch size</caption><thead><tr>'
        + '<th scope="col">ID</th><th scope="col">Point</th><th scope="col">Batch size</th><th scope="col">Measured cost</th><th scope="col">Source</th>'
        + `</tr></thead><tbody>${rows}</tbody></table></div>`;
    } else {
      costContent = '<p class="empty">No send-cost points are loaded. Import a send-cost JSON or CSV file, or add points to the workspace.</p>';
    }

    return `<section class="panel"><h2>Measurements</h2><p class="panel-note">${e(plural(measurements.length, 'record', 'records'))}. Source values are shown as recorded; blank dates stay blank.</p>${measurementContent}</section>`
      + `<section class="panel"><h2>Send costs</h2><p class="panel-note">${e(plural(costs.length, 'point', 'points'))}. Values are shown exactly as recorded; no per-item cost is inferred.</p>${costContent}</section>`;
  }

  function gateView(workspace, e) {
    const gate = asList(workspace.gate);
    if (!gate.length) {
      return '<section class="panel"><h2>Release gate</h2><p class="empty">No release gate records are loaded. Source gate steps appear here when the workspace includes them.</p></section>';
    }
    const steps = gate.map((record, index) => {
      const title = pick(record, 'title') || pick(record, 'id') || 'Untitled gate step';
      const description = pick(record, 'description');
      const id = pick(record, 'id');
      const status = pick(record, 'statusText', 'status') || 'Status not recorded';
      const idLine = id && id !== title ? `<p>${e(String(id))}</p>` : '';
      return `<li class="gate-step"><span class="gate-number" aria-hidden="true">${index + 1}</span>`
        + `<div class="gate-body"><h3>${e(String(title))}</h3>`
        + `${description !== null ? `<p>${e(String(description))}</p>` : ''}${idLine}</div>`
        + `<span class="gate-status">${e(String(status))}</span></li>`;
    }).join('');
    return `<section class="panel"><h2>Release gate</h2><p class="panel-note">${e(plural(gate.length, 'source record', 'source records'))}. Titles, descriptions and statuses are shown exactly as recorded; no gate state is calculated.</p>`
      + `<ol class="gate-list">${steps}</ol></section>`;
  }

  function renderInsights(workspace, section, esc, icon) {
    const e = escaper(esc);
    const w = asObject(workspace);
    const active = INSIGHT_TABS.some(([id]) => id === section) ? section : 'overview';
    let content;
    if (active === 'measurements') content = measurementsView(w, e);
    else if (active === 'gate') content = gateView(w, e);
    else content = overviewView(w, e);
    return sectionTabs(INSIGHT_TABS, active, 'insights', 'Insights sections', e)
      + tabPanel(active, 'insights', content);
  }

  function formatTime(value, e) {
    if (value === null || value === undefined || trim(value) === '') return 'Time not recorded';
    const date = new Date(value);
    if (Number.isNaN(date.getTime())) return e(String(value));
    const text = date.toLocaleString(undefined, {
      year: 'numeric', month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit',
    });
    return `<time datetime="${e(String(value))}">${e(text)}</time>`;
  }

  function describeEvent(event, e) {
    const type = trim(event.type);
    const from = event.from ?? event.details?.from;
    const to = event.to ?? event.details?.to;
    if (type === 'move' || type === 'status_changed') {
      const fromLabel = statusLabel(from);
      const toLabel = statusLabel(to);
      if (fromLabel && toLabel) return `Moved from ${e(fromLabel)} to ${e(toLabel)}`;
      return 'Moved task';
    }
    if (type === 'rename-workstream') {
      const fromName = trim(event.from);
      const toName = trim(event.to);
      return fromName && toName ? `Renamed workstream from ${e(fromName)} to ${e(toName)}` : 'Renamed workstream';
    }
    if (type === 'create' || type === 'task_created') return 'Created task';
    if (type === 'edit') return 'Edited task';
    if (type === 'archive') return 'Archived task';
    if (type === 'unarchive') return 'Restored task';
    if (type === 'task_reordered') return 'Reordered task';
    if (type === 'settings') return 'Changed workspace settings';
    if (type === 'undo') return 'Undid the last change';
    if (type === 'import') return 'Imported a file';
    if (type === 'tasks_imported') return `Imported ${e(String(Number(event.details?.count) || 0))} task records`;
    if (type === 'measurements_imported') return `Imported ${e(String(Number(event.details?.count) || 0))} measurement records`;
    if (type === 'measurement_added') {
      const label = event.details?.label || event.title;
      return label ? `Added measurement ${e(String(label))}` : 'Added measurement';
    }
    return type ? e(type.replace(/_/g, ' ')) : 'Recorded change';
  }

  function activityRow(event, taskIds, e) {
    const record = asObject(event);
    const taskId = pick(record, 'id', 'taskId');
    const hiddenTitle = !taskId && ['settings', 'rename-workstream', 'undo'].includes(trim(record.type));
    const title = hiddenTitle ? null : pick(record, 'title');
    const actor = pick(record, 'actor') || 'Local user';
    const task = taskIds.has(taskId)
      ? `<button type="button" class="action-button" data-task="${e(String(taskId))}" aria-label="${e(`Open task ${taskId}${title ? `: ${title}` : ''}`)}">${e(String(taskId))}</button>`
         + (title ? `<span> ${e(String(title))}</span>` : '')
      : e([taskId, title].filter(Boolean).join(' · ') || 'Not applicable');
    return `<tr><td>${formatTime(pick(record, 'at', 'recorded_at'), e)}</td>`
      + `<td>${describeEvent(record, e)}</td><td>${task}</td><td>${e(String(actor))}</td></tr>`;
  }

  function renderActivity(workspace, esc, icon) {
    const e = escaper(esc);
    const ico = iconer(icon);
    const w = asObject(workspace);
    const history = asList(w.history);
    const taskIds = new Set(asList(w.tasks).map(task => task.id));
    const content = history.length
      ? '<div class="table-wrap"><table><caption class="sr-only">Recorded workspace changes, newest first</caption><thead><tr>'
        + '<th scope="col">Recorded</th><th scope="col">Change</th><th scope="col">Task / record</th><th scope="col">Actor</th>'
        + `</tr></thead><tbody>${history.slice().reverse().map(event => activityRow(event, taskIds, e)).join('')}</tbody></table></div>`
      : '<p class="empty">No changes have been recorded yet. Status moves, edits, imports, settings changes and archive actions are recorded here with a timestamp. Earlier source history is not reconstructed.</p>';
    const exportButton = history.length ? `<button type="button" class="action-button" data-action="export-activity">${ico('export')} Export activity</button>` : '';
    return `<section class="panel"><h2>Activity</h2><p class="panel-note">${e(plural(history.length, 'recorded change', 'recorded changes'))}. Newest first.</p>${exportButton}${content}</section>`;
  }

  function selectField(name, label, value, options, help, e) {
    return `<label class="form-field"><span>${e(label)}</span><select name="${e(name)}">`
      + options.map(([id, text]) => `<option value="${e(id)}"${id === value ? ' selected' : ''}>${e(text)}</option>`).join('')
      + `</select>${help ? `<small class="hint">${e(help)}</small>` : ''}</label>`;
  }

  function appearancePanel(workspace, e) {
    const preferences = asObject(workspace.preferences);
    return `<section class="panel"><h2>Appearance</h2><p class="panel-note">Saved with this workspace. System follows your device setting.</p>`
      + '<form data-form="preferences"><div class="form-grid">'
      + selectField('theme', 'Theme', choice(preferences.theme, THEMES), THEMES, 'System follows the operating system.', e)
      + selectField('accent', 'Accent', choice(preferences.accent, ACCENTS), ACCENTS, 'Used for active controls and primary actions.', e)
      + selectField('text', 'Text size', choice(preferences.text, TEXT_SIZES), TEXT_SIZES, 'Bigger text can change how many lanes fit.', e)
      + selectField('motion', 'Motion', choice(preferences.motion, MOTIONS), MOTIONS, 'Reduced limits non-essential movement.', e)
      + '<div class="form-actions"><button type="submit" class="action-button primary">Save preferences</button></div></div></form></section>';
  }

  function workspacePanel(workspace, e) {
    const preferences = asObject(workspace.preferences);
    const names = [...new Set(activeTasks(workspace).map(task => trim(pick(task, 'workstream')) || 'Unassigned'))]
      .sort((left, right) => left.localeCompare(right));
    const workstreams = names.length
      ? '<div class="table-wrap"><table><caption class="sr-only">Workstreams derived from tasks</caption><thead><tr>'
        + '<th scope="col">Workstream</th><th scope="col">Tasks</th><th scope="col">Completed</th>'
        + `</tr></thead><tbody>${names.map(name => {
          const subset = activeTasks(workspace).filter(task => (trim(pick(task, 'workstream')) || 'Unassigned') === name);
          return `<tr><td>${e(name)}</td><td>${subset.length}</td><td>${statusCounts(subset).done}</td></tr>`;
        }).join('')}</tbody></table></div>`
      : '<p class="empty">No tasks have a workstream yet. Add a task or set its workstream to see it here.</p>';
    return `<section class="panel"><h2>Workspace</h2><p class="panel-note">The workspace name appears above the board and in backups.</p>`
      + '<form data-form="workspace"><div class="form-grid">'
      + '<label class="form-field"><span>Workspace name</span>'
      + `<input type="text" name="project" value="${e(String(workspace.project ?? ''))}" placeholder="ReiFold" maxlength="80" autocomplete="off" required>`
      + '</label>'
      + selectField('layout', 'Default layout', choice(preferences.layout, LAYOUTS), LAYOUTS, 'Board opens columns; list opens one sorted list.', e)
      + '<div class="form-actions"><button type="submit" class="action-button primary">Save workspace</button></div></div></form>'
      + `<h3>Workstreams</h3><p class="panel-note">Derived from active tasks in this workspace. Edit a task to change its workstream.</p>${workstreams}`
      + (names.length
        ? '<h3>Rename workstream</h3><p class="panel-note">Renames the workstream on every task that uses it.</p>'
          + '<form data-form="rename-workstream"><div class="form-grid">'
          + `<label class="form-field"><span>Workstream to rename</span><select name="from">${names.map(name => `<option value="${e(name)}">${e(name)}</option>`).join('')}</select></label>`
          + '<label class="form-field"><span>New name</span><input type="text" name="to" maxlength="100" autocomplete="off" placeholder="New workstream name" required></label>'
          + '<div class="form-actions"><button type="submit" class="action-button primary">Rename workstream</button></div></div></form>'
        : '')
      + '</section>';
  }

  function actionCard(title, description, action, buttonLabel, iconName, e, ico) {
    return `<div class="action-item"><h3>${e(title)}</h3><p>${e(description)}</p>`
      + `<button type="button" class="action-button" data-action="${e(action)}">${ico(iconName)} ${e(buttonLabel)}</button></div>`;
  }

  function dataPanel(workspace, e, ico, cloud) {
    const tasks = activeTasks(workspace);
    const archived = Math.max(0, asList(workspace.tasks).length - tasks.length);
    const rows = [
      ['Active tasks', archived ? `${tasks.length} · ${archived} archived` : String(tasks.length)],
      ['Measurements', String(asList(workspace.measurements).length)],
      ['Send-cost points', String(asList(workspace.costs).length)],
      ['Release gate records', String(asList(workspace.gate).length)],
      ['Recorded changes', String(asList(workspace.history).length)],
    ].map(([label, value]) => `<tr><td>${e(label)}</td><td>${e(value)}</td></tr>`).join('');
    const storage = cloud ? 'This workspace is saved to your Supabase account.' : 'Workspace data stays in this browser unless you export it.';
    return `<section class="panel"><h2>Data</h2><p class="panel-note">${storage}</p>`
      + '<div class="table-wrap"><table><caption class="sr-only">Workspace data summary</caption><thead><tr>'
      + `<th scope="col">Record type</th><th scope="col">Count</th></tr></thead><tbody>${rows}</tbody></table></div>`
      + '<h3>Manage data</h3><div class="settings-grid">'
      + actionCard('Import file', 'Choose JSON, CSV, TSV or Markdown. The import is checked before it changes the workspace.', 'import', 'Import', 'import', e, ico)
      + actionCard('Export backup', 'Download a complete JSON backup of tasks, measurements, send costs, release gate, settings and recorded changes.', 'export-json', 'Export JSON', 'export', e, ico)
      + actionCard('Export tasks', 'Download active tasks as CSV for spreadsheets. Measurements, gate records and settings are not included.', 'export-csv', 'Export CSV', 'export', e, ico)
      + actionCard('Restore workspace', 'Replace this workspace with a full ReiFold JSON backup. Export a backup first to keep the current data.', 'restore', 'Restore', 'restore', e, ico)
      + '</div></section>';
  }

  function renderSettings(workspace, section, esc, icon, cloud = false) {
    const e = escaper(esc);
    const ico = iconer(icon);
    const w = asObject(workspace);
    const active = SETTINGS_TABS.some(([id]) => id === section) ? section : 'appearance';
    let content;
    if (active === 'workspace') content = workspacePanel(w, e);
    else if (active === 'data') content = dataPanel(w, e, ico, cloud);
    else content = appearancePanel(w, e);
    return sectionTabs(SETTINGS_TABS, active, 'settings', 'Settings sections', e)
      + tabPanel(active, 'settings', content);
  }

  return { renderInsights, renderActivity, renderSettings };
});
