((root, factory) => {
  const api = factory();
  if (typeof module === 'object' && module.exports) module.exports = api;
  else root.ReifoldModel = api;
})(globalThis, () => {
  'use strict';

  const STATUSES = [
    { id: 'progress', label: 'In Progress' }, { id: 'todo', label: 'To Do' },
    { id: 'blocked', label: 'Blocked' }, { id: 'deferred', label: 'Deferred' },
    { id: 'done', label: 'Completed' },
  ];
  const fields = [
    'id', 'title', 'status', 'workstream', 'category', 'subcategory', 'description', 'done_so_far',
    'remaining', 'next_action', 'blocker', 'reason', 'evidence', 'depends_on', 'priority', 'size', 'area', 'when',
  ];
  const options = {
    theme: ['system', 'light', 'dark'], accent: ['iris', 'teal', 'amber'],
    text: ['standard', 'large', 'larger'], motion: ['system', 'reduced'],
    layout: ['board', 'list'], rail: ['expanded', 'collapsed'],
  };
  const taskAliases = {
    workstream: ['area'], category: ['cat'], subcategory: ['sub'], next_action: ['next'],
    done_so_far: ['doneSoFar', 'sofar'], remaining: ['remain'], depends_on: ['dependency', 'dep'],
    priority: ['pri'],
  };
  const copy = value => JSON.parse(JSON.stringify(value));
  const string = value => String(value ?? '').trim();
  const header = value => string(value).toLowerCase().replace(/[\s-]+/g, '_');
  const isHistorical = row => row.duplicate === true || /^(true|yes|1)$/i.test(string(row.duplicate ?? row.dup));

  function status(value) {
    const key = header(value);
    const aliases = { in_progress: 'progress', to_do: 'todo', completed: 'done', complete: 'done', open: 'todo' };
    const result = Object.hasOwn(aliases, key) ? aliases[key] : key;
    if (!STATUSES.some(item => item.id === result)) throw new Error(`Unknown status: ${value || '(empty)'}`);
    return result;
  }

  function records(value, name) {
    if (value === undefined) return [];
    if (!Array.isArray(value) || value.some(item => !item || typeof item !== 'object' || Array.isArray(item))) {
      throw new Error(`${name} must be an array of records.`);
    }
    return copy(value);
  }

  function metricRecords(value, name, numericFields) {
    return records(value, name).map((item, index) => {
      if (!string(item.id) && !string(item.label) && !string(item.title)) {
        throw new Error(`${name} row ${index + 1}: enter an ID or label.`);
      }
      for (const field of numericFields) {
        if (!Object.hasOwn(item, field)) continue;
        if (!string(item[field])) { item[field] = null; continue; }
        const number = Number(item[field]);
        if (!Number.isFinite(number) || !['string', 'number'].includes(typeof item[field])) {
          throw new Error(`${name} row ${index + 1}: ${field} must be a number.`);
        }
        item[field] = number;
      }
      return item;
    });
  }

  function normalizeTask(row, number) {
    const id = string(row.id || row.key);
    if (!id || id.length > 100 || /\s/.test(id)) throw new Error(`Record ${number}: use a task ID of 1 to 100 characters without spaces.`);
    if (!string(row.title)) throw new Error(`${id}: a title is required.`);
    const valueOf = field => string(row[field]) ? row[field] : (taskAliases[field] || []).map(alias => row[alias]).find(value => string(value));
    let taskStatus;
    try { taskStatus = status(row.status || 'todo'); }
    catch (error) { throw new Error(`${id}: ${error.message}`); }
    return {
      ...Object.fromEntries(fields.map(field => [field, string(valueOf(field))])),
      id, status: taskStatus, workstream: string(valueOf('workstream')) || 'Unassigned',
      history: records(row.history, `${id} history`),
      ...(row.archived === true ? { archived: true } : {}),
    };
  }

  function collectTasks(input, errors, warnings) {
    const byId = new Map();
    input.forEach((row, index) => {
      try {
        const task = normalizeTask(row, index + 1);
        const historical = isHistorical(row);
        const bucket = byId.get(task.id) || { current: [], historical: [] };
        if (historical) bucket.historical.push({ ...task, note: string(row.duplicate_note ?? row.note) });
        else bucket.current.push(task);
        byId.set(task.id, bucket);
      } catch (error) { errors.push(`Row ${index + 1}: ${error.message}`); }
    });
    const result = [];
    for (const [id, bucket] of byId) {
      if (bucket.current.length === 1) {
        const [task] = bucket.current;
        task.history.push(...bucket.historical);
        if (bucket.historical.length) warnings.push(`${id}: preserved ${bucket.historical.length} historical record(s).`);
        result.push(task);
      } else if (bucket.current.length === 0 && bucket.historical.length === 1) {
        warnings.push(`${id}: historical record has no matching current task.`);
        result.push(bucket.historical[0]);
      } else errors.push(`${id}: multiple records without one identifiable current task.`);
    }
    return result;
  }

  function preferences(input = {}) {
    if (!input || typeof input !== 'object' || Array.isArray(input)) throw new Error('Preferences must be an object.');
    return Object.fromEntries(Object.entries(options).map(([key, allowed]) => {
      const value = input[key] ?? allowed[0];
      if (!allowed.includes(value)) throw new Error(`Unknown ${key} preference: ${value}`);
      return [key, value];
    }));
  }

  function createWorkspace(input = {}) {
    if (!input || typeof input !== 'object' || Array.isArray(input)) throw new Error('Expected a workspace object.');
    if (input.schema_version !== undefined && input.schema_version !== 1) throw new Error('This workspace file comes from a version ReiFold cannot read.');
    const errors = [];
    const tasks = collectTasks(records(input.tasks, 'Tasks'), errors, []);
    if (errors.length) throw new Error(errors.join('\n'));
    return {
      schema_version: 1, project: string(input.project) || 'ReiFold',
      revision: Number.isSafeInteger(input.revision) && input.revision >= 0 ? input.revision : 0,
      tasks, measurements: metricRecords(input.measurements, 'Measurements', ['n', 'min', 'median', 'max', 'target']),
      costs: metricRecords(input.costs ?? input.send_cost_points, 'Send costs', ['batch_size', 'value']),
      gate: records(input.gate, 'Release gate'), history: records(input.history, 'History'),
      preferences: preferences(input.preferences),
    };
  }

  function parseDelimited(text, delimiter) {
    const rows = [];
    let row = [], field = '', quoted = false, afterQuote = false;
    for (let index = 0; index <= text.length; index += 1) {
      const char = text[index];
      if (quoted) {
        if (char === undefined) throw new Error('A quoted field is missing its closing quote.');
        if (char === '"' && text[index + 1] === '"') { field += '"'; index += 1; }
        else if (char === '"') { quoted = false; afterQuote = true; }
        else field += char;
        continue;
      }
      if (char === '"' && !field && !afterQuote) { quoted = true; continue; }
      if (char === delimiter || char === '\n' || char === '\r' || char === undefined) {
        row.push(field);
        field = '';
        afterQuote = false;
        if (char !== delimiter) {
          if (row.some(value => value.trim())) rows.push(row);
          row = [];
          if (char === '\r' && text[index + 1] === '\n') index += 1;
        }
        continue;
      }
      if (afterQuote || char === '"') throw new Error(`Row ${rows.length + 1} has a quotation mark that is not closed.`);
      field += char;
    }
    if (!rows.length) throw new Error('The file has no header row.');
    const columns = rows.shift().map(header);
    if (columns.some(key => !key) || new Set(columns).size !== columns.length) throw new Error('Column names must be present and unique.');
    return { columns, rows: rows.map((values, index) => {
      if (values.length !== columns.length) throw new Error(`Row ${index + 2}: expected ${columns.length} columns, found ${values.length}.`);
      return Object.fromEntries(columns.map((key, column) => [key, values[column]]));
    }) };
  }

  function parseMarkdown(text) {
    let workstream = '', category = '', columns = [];
    const tasks = [];
    const lines = text.replace(/<!--[\s\S]*?-->/g, comment => comment.replace(/[^\r\n]/g, '')).split(/\r?\n/);
    for (const [index, line] of lines.entries()) {
      const heading = line.match(/^(#{2,3})\s+(.+)$/);
      if (heading) {
        if (heading[1].length === 2) { workstream = heading[2]; category = ''; }
        else category = heading[2];
        columns = [];
      } else if (line.trim().startsWith('|')) {
        const cells = line.trim().replace(/^\||\|$/g, '').split(/(?<!\\)\|/).map(value => value.replace(/\\\|/g, '|').trim());
        if (cells.every(value => /^:?-{3,}:?$/.test(value))) continue;
        if (!columns.length) {
          columns = cells.map(header);
          if (columns.some(key => !key) || new Set(columns).size !== columns.length) {
            throw new Error(`Markdown line ${index + 1}: column names must be present and unique.`);
          }
          continue;
        }
        if (cells.length !== columns.length) throw new Error(`Markdown line ${index + 1}: expected ${columns.length} cells, found ${cells.length}.`);
        tasks.push({ workstream, category, ...Object.fromEntries(columns.map((key, i) => [key, cells[i] || ''])) });
      } else {
        const item = line.match(/^\s*[-*]\s+\[([ xX])\]\s+([^|]+)\|(.+)$/);
        if (item) tasks.push({ id: item[2].trim(), title: item[3].trim(), status: item[1] === ' ' ? 'todo' : 'done', workstream, category });
      }
    }
    return { tasks };
  }

  function parseData(filename, text) {
    text = text.replace(/^\uFEFF/, '');
    if (/\.json$/i.test(filename)) {
      const value = JSON.parse(text);
      return Array.isArray(value) ? { tasks: value } : value;
    }
    if (/\.md$|\.markdown$/i.test(filename)) return parseMarkdown(text);
    if (!/\.csv$|\.tsv$/i.test(filename)) throw new Error('Choose a backup, spreadsheet, or Markdown file.');
    const { columns, rows } = parseDelimited(text, /\.tsv$/i.test(filename) ? '\t' : ',');
    if (columns.includes('title')) return { tasks: rows };
    if (columns.includes('label') && (columns.includes('kind') || columns.includes('batch_size'))) {
      const costs = [], measurements = [];
      for (const row of rows) {
        if (!columns.includes('kind') || header(row.kind) === 'send_cost' || string(row.batch_size) || string(row.value)) costs.push(row);
        else measurements.push(row);
      }
      return { measurements, costs };
    }
    throw new Error('Use a ReiFold task or measurement template.');
  }

  function previewImport(filename, text, workspace, mode = 'merge') {
    const errors = [], warnings = [];
    let added = 0, updated = 0;
    try {
      if (mode !== 'merge' && mode !== 'restore') throw new Error(`Unknown import mode: ${mode}`);
      const input = parseData(filename, text);
      if (!input || typeof input !== 'object') throw new Error('Expected an object or array of records.');
      if (input.schema_version !== undefined && ![1, 2].includes(input.schema_version)) throw new Error('This workspace file comes from a version ReiFold cannot read.');
      if (mode === 'restore') {
        if (input.schema_version === 2) throw new Error('This is an older backup. Use Import to add its tasks. Restore needs a complete ReiFold backup file.');
        const collections = ['tasks', 'measurements', 'costs', 'gate', 'history'];
        if (input.schema_version !== 1 || collections.some(key => !Array.isArray(input[key])) ||
            !input.preferences || !string(input.project) || !Number.isSafeInteger(input.revision) || input.revision < 0) {
          throw new Error('Restore needs a complete ReiFold backup file.');
        }
        const next = createWorkspace(input);
        next.revision = workspace.revision + 1;
        return { workspace: next, errors, warnings, added: next.tasks.length, updated };
      }
      const existing = new Map(workspace.tasks.map(task => [task.id, task]));
      const incomingRows = records(input.tasks, 'Tasks').map(row => {
        const previous = existing.get(string(row.id || row.key));
        if (!previous || isHistorical(row)) return row;
        const nonempty = Object.fromEntries(Object.entries(row).filter(([, value]) => typeof value !== 'string' || value.trim()));
        const merged = { ...previous, ...nonempty };
        for (const [field, aliases] of Object.entries(taskAliases)) {
          if (Object.hasOwn(nonempty, field)) continue;
          const alias = aliases.find(key => Object.hasOwn(nonempty, key));
          if (alias) merged[field] = nonempty[alias];
        }
        return merged;
      });
      const incoming = collectTasks(incomingRows, errors, warnings);
      const loaded = createWorkspace({ ...input, schema_version: 1, tasks: incoming });
      if (!incoming.length && !loaded.measurements.length && !loaded.costs.length && !loaded.gate.length && !errors.length) {
        errors.push('The file contains no task, measurement, or release gate records.');
      }
      if (errors.length) return { workspace: null, errors, warnings, added, updated };
      const next = copy(workspace);
      for (const task of incoming) {
        const index = next.tasks.findIndex(item => item.id === task.id);
        if (index === -1) { next.tasks.push(task); added += 1; continue; }
        const previous = next.tasks[index];
        if (previous.status !== task.status) warnings.push(`${task.id}: status changes from ${previous.status} to ${task.status}.`);
        const history = new Map([...previous.history, ...task.history].map(item => [JSON.stringify(item), item]));
        next.tasks[index] = { ...task, history: [...history.values()] };
        updated += 1;
      }
      for (const key of ['measurements', 'costs', 'gate']) {
        const grouped = new Map(next[key].map(item => [item.id || item.title || item.label, item]));
        for (const item of loaded[key]) {
          const id = item.id || item.title || item.label;
          if (!id) throw new Error(`${key}: each record must have an ID, title, or label.`);
          grouped.set(id, item);
        }
        next[key] = [...grouped.values()];
      }
      if (input.schema_version === 2 && Array.isArray(input.activity_history)) {
        const unique = new Map([...next.history, ...records(input.activity_history, 'Activity history')]
          .map(item => [JSON.stringify(item), item]));
        next.history = [...unique.values()];
      }
      if (!workspace.tasks.length && input.project) next.project = loaded.project;
      return { workspace: recordChange(next, { type: 'import', title: filename }), errors, warnings, added, updated };
    } catch (error) {
      errors.push(error.message);
      return { workspace: null, errors, warnings, added, updated };
    }
  }

  function recordChange(workspace, event) {
    workspace.revision += 1;
    workspace.history.push({ ...event, at: new Date().toISOString() });
    return workspace;
  }

  function applyCommand(workspace, command) {
    if (!command || typeof command !== 'object') throw new Error('A command object is required.');
    const next = copy(workspace);
    const { type, id, task, beforeId, actor } = command;
    const current = next.tasks.find(item => item.id === id);
    const event = { type, actor: string(actor) || 'Local user' };
    if (type === 'rename-workstream') {
      const from = string(command.from), to = string(command.to);
      if (!from || !to || from === to) throw new Error('Choose a workstream and enter a different name.');
      if (!next.tasks.some(item => item.workstream === from)) throw new Error(`Workstream ${from} was not found.`);
      if (next.tasks.some(item => item.workstream.toLowerCase() === to.toLowerCase() && item.workstream !== from)) {
        throw new Error(`Workstream ${to} already exists.`);
      }
      for (const item of next.tasks) if (item.workstream === from) item.workstream = to;
      return recordChange(next, { ...event, from, to, title: `Renamed workstream: ${from} to ${to}` });
    }
    if (type === 'settings') {
      next.preferences = preferences({ ...next.preferences, ...command.preferences });
      if (command.project !== undefined) {
        if (!string(command.project)) throw new Error('Enter a workspace name.');
        next.project = string(command.project);
      }
      return recordChange(next, { ...event, title: 'Workspace settings' });
    }
    if (type === 'create') {
      const created = normalizeTask(task || {}, next.tasks.length + 1);
      if (next.tasks.some(item => item.id === created.id)) throw new Error(`${created.id} already exists.`);
      next.tasks.push(created);
      return recordChange(next, { ...event, id: created.id, title: created.title, to: created.status });
    }
    if (!current) throw new Error(`Task ${id || '(missing ID)'} was not found.`);
    Object.assign(event, { id, title: current.title });
    switch (type) {
      case 'edit': {
        if (current.archived) throw new Error('Restore the task before editing it.');
        const edited = normalizeTask({ ...current, ...task, id, history: current.history, status: current.status }, 1);
        Object.assign(current, edited);
        event.title = edited.title;
        break;
      }
      case 'move': {
        if (current.archived) throw new Error('Restore the task before moving it.');
        event.from = current.status;
        event.to = status(command.status);
        if (event.from === event.to) event.type = 'task_reordered';
        const target = beforeId && next.tasks.find(item => item.id === beforeId);
        if (beforeId && (!target || target === current || target.archived || target.status !== event.to)) {
          throw new Error('Choose a different task in the destination lane.');
        }
        current.status = event.to;
        next.tasks.splice(next.tasks.indexOf(current), 1);
        next.tasks.splice(target ? next.tasks.indexOf(target) : next.tasks.length, 0, current);
        break;
      }
      case 'archive':
        if (current.archived) { delete current.archived; event.type = 'unarchive'; }
        else current.archived = true;
        break;
      default: throw new Error(`Unknown command: ${type}`);
    }
    return recordChange(next, event);
  }

  function exportCSV(workspace) {
    const quote = value => {
      const text = String(value ?? '');
      const safe = /^[\s\uFEFF]*[=+@-]|^[\t\r\n]/.test(text) ? `'${text}` : text;
      return `"${safe.replace(/"/g, '""')}"`;
    };
    return [fields.join(','), ...workspace.tasks.filter(task => !task.archived)
      .map(task => fields.map(field => quote(task[field])).join(','))].join('\r\n');
  }

  return { STATUSES, createWorkspace, previewImport, exportCSV, applyCommand };
});
