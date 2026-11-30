#!/usr/bin/env node
'use strict';

const fs = require('node:fs');
const path = require('node:path');
const { randomBytes } = require('node:crypto');

const DEFAULT_WORKSPACE = 'reifold-workspace.json';
const STATUS_IDS = ['progress', 'todo', 'blocked', 'deferred', 'done'];
const STATUS_ALIASES = {
  in_progress: 'progress',
  to_do: 'todo',
  completed: 'done',
  complete: 'done',
  open: 'todo',
};
const PREFERENCE_KEYS = ['theme', 'accent', 'text', 'motion', 'layout', 'rail'];
const TASK_FLAGS = {
  title: 'title',
  workstream: 'workstream',
  category: 'category',
  subcategory: 'subcategory',
  description: 'description',
  'done-so-far': 'done_so_far',
  remaining: 'remaining',
  'next-action': 'next_action',
  blocker: 'blocker',
  reason: 'reason',
  evidence: 'evidence',
  'depends-on': 'depends_on',
  priority: 'priority',
  size: 'size',
  area: 'area',
  when: 'when',
};
const BOOLEAN_FLAGS = new Set(['help', 'json', 'apply', 'in-place', 'force', 'all', 'unarchive']);
const SHORT_FLAGS = { h: 'help' };
const WRITE_FLAGS = ['apply', 'out', 'in-place', 'force'];

const USAGE = [
  'ReiFold workspace CLI',
  '',
  'Usage:',
  '  node app/cli.cjs <command> [argument] [options]',
  '',
  'Commands:',
  '  help                          Show this help',
  '  init                          Create an empty workspace file',
  '  list                          List tasks',
  '  inspect <id>                  Show one task',
  '  validate                      Check a workspace file',
  '  import <file>                 Preview or apply an import',
  '  create                        Add a task',
  '  edit <id>                     Change task fields',
  '  move <id> --status <status>   Move a task between lanes',
  '  archive <id>                  Archive a task, or restore it with --unarchive',
  '  settings                      Change workspace preferences or name',
  '  rename-workstream <old> --to <new>  Rename a workstream everywhere',
  '  export                        Write tasks as CSV',
  '',
  'Options:',
  '  --file <path>     Workspace file (default: reifold-workspace.json)',
  '  --json            Print one JSON object on stdout',
  '  --help, -h        Show this help',
  '',
  'Saving:',
  '  Commands that change the workspace only preview by default.',
  '  Add --apply with --out <file> to write a new file, or --apply --in-place',
  '  to rewrite the source. --in-place cannot be combined with a different --out.',
  '  Existing output files need --force.',
  '',
  'Statuses: progress, todo, blocked, deferred, done (in-progress and completed also work).',
  '',
  'Examples:',
  '  node app/cli.cjs init --out board.json --project "My project"',
  '  node app/cli.cjs list --file board.json --status progress',
  '  node app/cli.cjs import tasks.csv --file board.json --json',
  '  node app/cli.cjs move ABC-1 --status done --file board.json --apply --out next.json',
  '  node app/cli.cjs export --file board.json --out tasks.csv',
].join('\n');

const COMMANDS = {
  help: { positional: 0, flags: ['json'] },
  init: { positional: 0, flags: ['out', 'file', 'project', 'force', 'json'] },
  list: { positional: 0, flags: ['file', 'status', 'workstream', 'all', 'json'] },
  inspect: { positional: 1, flags: ['file', 'json'] },
  validate: { positional: 0, flags: ['file', 'json'] },
  import: { positional: 1, flags: ['file', 'mode', 'json', ...WRITE_FLAGS] },
  create: { positional: 0, flags: ['file', 'id', 'status', 'actor', 'json', ...WRITE_FLAGS, ...Object.keys(TASK_FLAGS)] },
  edit: { positional: 1, flags: ['file', 'actor', 'json', ...WRITE_FLAGS, ...Object.keys(TASK_FLAGS)] },
  move: { positional: 1, flags: ['file', 'status', 'before', 'actor', 'json', ...WRITE_FLAGS] },
  archive: { positional: 1, flags: ['file', 'unarchive', 'actor', 'json', ...WRITE_FLAGS] },
  settings: { positional: 0, flags: ['file', 'project', 'actor', 'json', ...WRITE_FLAGS, ...PREFERENCE_KEYS] },
  'rename-workstream': { positional: 1, flags: ['file', 'to', 'actor', 'json', ...WRITE_FLAGS] },
  export: { positional: 0, flags: ['file', 'out', 'in-place', 'force', 'json'] },
};

class UsageError extends Error {}

function parseArgs(argv) {
  const positional = [];
  const flags = {};
  for (let index = 0; index < argv.length; index += 1) {
    const token = argv[index];
    if (token === '--') {
      positional.push(...argv.slice(index + 1));
      break;
    }
    if (token.startsWith('--')) {
      const body = token.slice(2);
      const equals = body.indexOf('=');
      const name = equals === -1 ? body : body.slice(0, equals);
      const inline = equals === -1 ? undefined : body.slice(equals + 1);
      if (!name) throw new UsageError('An option name is missing after --.');
      if (BOOLEAN_FLAGS.has(name)) {
        if (inline !== undefined) throw new UsageError(`Option --${name} takes no value.`);
        flags[name] = true;
        continue;
      }
      let value = inline;
      if (value === undefined) {
        const next = argv[index + 1];
        if (next === undefined || (next.startsWith('-') && next !== '-')) {
          throw new UsageError(`Option --${name} needs a value.`);
        }
        value = next;
        index += 1;
      }
      flags[name] = value;
      continue;
    }
    if (token.startsWith('-') && token !== '-') {
      const name = SHORT_FLAGS[token.slice(1)];
      if (!name) throw new UsageError(`Unknown option: ${token}`);
      flags[name] = true;
      continue;
    }
    positional.push(token);
  }
  return { positional, flags };
}

function run(argv = [], options = {}) {
  const model = options.model || require('./model.js');
  const cwd = options.cwd || process.cwd();
  const stdout = options.stdout || (text => process.stdout.write(text));
  const stderr = options.stderr || (text => process.stderr.write(text));
  const io = { model, cwd, stdout, stderr };
  const wantsJsonHint = argv.includes('--json');

  let parsed;
  try {
    parsed = parseArgs(argv);
  } catch (error) {
    if (!(error instanceof UsageError)) throw error;
    if (wantsJsonHint) io.stdout(JSON.stringify({ ok: false, command: null, errors: [error.message] }) + '\n');
    else io.stderr(`reifold: ${error.message}\n`);
    return 2;
  }

  const wantsJson = parsed.flags.json === true;
  if (parsed.flags.help) return finish(io, wantsJson, helpResult());

  const [name = 'help', ...rest] = parsed.positional;
  try {
    if (name === 'help') return finish(io, wantsJson, helpResult());
    const spec = COMMANDS[name];
    if (!spec) throw new UsageError(`Unknown command: ${name}. Run "node app/cli.cjs help" for usage.`);
    if (rest.length < spec.positional) {
      throw new UsageError(`${name} needs ${spec.positional === 1 ? 'one argument' : `${spec.positional} arguments`}.`);
    }
    if (rest.length > spec.positional) throw new UsageError(`Unexpected argument: ${rest[spec.positional]}.`);
    const allowed = new Set([...spec.flags, 'help']);
    for (const key of Object.keys(parsed.flags)) {
      if (!allowed.has(key)) throw new UsageError(`Unknown option --${key} for ${name}.`);
    }
    return finish(io, wantsJson, execute(io, name, rest, parsed.flags));
  } catch (error) {
    return fail(io, wantsJson, name, error);
  }
}

function execute(io, name, positionals, flags) {
  switch (name) {
    case 'init': return commandInit(io, flags);
    case 'list': return commandList(io, flags);
    case 'inspect': return commandInspect(io, positionals[0], flags);
    case 'validate': return commandValidate(io, flags);
    case 'import': return commandImport(io, positionals[0], flags);
    case 'create': return commandCreate(io, flags);
    case 'edit': return commandEdit(io, positionals[0], flags);
    case 'move': return commandMove(io, positionals[0], flags);
    case 'archive': return commandArchive(io, positionals[0], flags);
    case 'settings': return commandSettings(io, flags);
    case 'rename-workstream': return commandRenameWorkstream(io, positionals[0], flags);
    case 'export': return commandExport(io, flags);
    default: throw new UsageError(`Unknown command: ${name}.`);
  }
}

function finish(io, wantsJson, result) {
  if (wantsJson) io.stdout(JSON.stringify(result.json) + '\n');
  else {
    if (result.text) io.stdout(result.text);
    if (result.stderr) io.stderr(result.stderr);
  }
  return Number.isInteger(result.exitCode) ? result.exitCode : 0;
}

function fail(io, wantsJson, command, error) {
  const usage = error instanceof UsageError;
  if (wantsJson) {
    io.stdout(JSON.stringify({ ok: false, command, errors: [error.message] }) + '\n');
  } else {
    io.stderr(`reifold: ${error.message}\n`);
    if (usage) io.stderr('Run "node app/cli.cjs help" for usage.\n');
  }
  return usage ? 2 : 1;
}

function helpResult() {
  return {
    json: { ok: true, command: 'help', usage: USAGE, commands: Object.keys(COMMANDS) },
    text: USAGE + '\n',
  };
}

function normalizeStatus(value) {
  const key = String(value).trim().toLowerCase().replace(/[\s-]+/g, '_');
  const result = Object.hasOwn(STATUS_ALIASES, key) ? STATUS_ALIASES[key] : key;
  if (!STATUS_IDS.includes(result)) throw new UsageError(`Unknown status: ${value}. Use ${STATUS_IDS.join(', ')}.`);
  return result;
}

function readWorkspaceFile(io, file) {
  const absolute = path.resolve(io.cwd, file || DEFAULT_WORKSPACE);
  let text;
  try {
    text = fs.readFileSync(absolute, 'utf8');
  } catch (error) {
    if (error.code === 'ENOENT') throw new Error(`Cannot read ${absolute}: file not found. Run "node app/cli.cjs init" to create a workspace.`);
    throw new Error(`Cannot read ${absolute}: ${error.message}`);
  }
  let raw;
  try {
    raw = JSON.parse(text);
  } catch (error) {
    throw new Error(`${absolute}: invalid JSON (${error.message}).`);
  }
  try {
    return { file: absolute, text, workspace: io.model.createWorkspace(raw) };
  } catch (error) {
    throw new Error(`${absolute}: ${error.message}`);
  }
}

function writeText(io, { target, sourceFile, text, inPlace, force, expectedSource }) {
  const absolute = path.resolve(io.cwd, target);
  const source = sourceFile ? path.resolve(io.cwd, sourceFile) : null;
  const sameFile = source !== null && absolute === source;
  if (sameFile && !inPlace) {
    throw new Error(`Refusing to overwrite ${absolute}. Pass --in-place to replace the source file, or choose a different --out.`);
  }
  if (sameFile && inPlace && typeof expectedSource === 'string') {
    let current;
    try {
      current = fs.readFileSync(absolute, 'utf8');
    } catch (error) {
      throw new Error(`Cannot re-read ${absolute} before writing: ${error.message}`);
    }
    if (current !== expectedSource) {
      throw new Error(`${absolute} changed while this command was running. Read it again before writing.`);
    }
  }
  const overwrite = sameFile ? inPlace : force === true;
  if (!overwrite && fs.existsSync(absolute)) {
    throw new Error(`${absolute} already exists. Pass --force to replace it, or choose a different --out.`);
  }
  fs.mkdirSync(path.dirname(absolute), { recursive: true });
  const temporary = path.join(path.dirname(absolute), `.reifold-${process.pid}-${randomBytes(6).toString('hex')}.tmp`);
  try {
    fs.writeFileSync(temporary, text, { flag: 'wx' });
    if (overwrite) {
      fs.renameSync(temporary, absolute);
    } else {
      fs.linkSync(temporary, absolute);
      try {
        fs.unlinkSync(temporary);
      } catch {
        // The target is already published; the finally block retries the cleanup.
      }
    }
  } catch (error) {
    if (!overwrite && error.code === 'EEXIST') {
      throw new Error(`${absolute} already exists. Pass --force to replace it, or choose a different --out.`);
    }
    throw error;
  } finally {
    try {
      if (fs.existsSync(temporary)) fs.unlinkSync(temporary);
    } catch {
      // Best-effort cleanup of the unique temporary file.
    }
  }
  return absolute;
}

function writeWorkspace(io, target, sourceFile, workspace, flags, expectedSource) {
  return writeText(io, {
    target,
    sourceFile,
    inPlace: flags['in-place'] === true,
    force: flags.force === true,
    expectedSource,
    text: JSON.stringify(workspace, null, 2) + '\n',
  });
}

function applyTarget(io, flags) {
  if (flags.apply !== true) return null;
  const source = flags.file || DEFAULT_WORKSPACE;
  if (flags.out && flags['in-place'] === true) {
    if (path.resolve(io.cwd, flags.out) !== path.resolve(io.cwd, source)) {
      throw new UsageError('--in-place rewrites the source file. Do not combine it with a different --out; use one or the other.');
    }
  }
  if (!flags.out && flags['in-place'] !== true) {
    throw new UsageError('Refusing to write without a target: pass --out <file>, or --in-place to rewrite the source file.');
  }
  return flags.out || source;
}

function commit(io, command, flags, target, source, next, change, message) {
  let out = null;
  if (target) out = writeWorkspace(io, target, source.file, next, flags, source.text);
  const from = source.workspace.revision;
  const json = {
    ok: true,
    command,
    applied: Boolean(target),
    dryRun: !target,
    file: source.file,
    out,
    revision: { from, to: next.revision },
    change,
    workspace: next,
  };
  const text = target
    ? `${message} Revision ${from} to ${next.revision}. Wrote ${out}.\n`
    : `${message} Revision ${from} to ${next.revision} (dry run, not saved). Add --apply --out <file> or --apply --in-place to write.\n`;
  return { json, text };
}

function taskFromFlags(flags) {
  const task = {};
  for (const [flag, field] of Object.entries(TASK_FLAGS)) {
    if (flags[flag] !== undefined) task[field] = String(flags[flag]);
  }
  return task;
}

function commandInit(io, flags) {
  const target = flags.out || flags.file || DEFAULT_WORKSPACE;
  const absolute = path.resolve(io.cwd, target);
  if (fs.existsSync(absolute) && flags.force !== true) {
    throw new Error(`${absolute} already exists. Pass --force to replace it, or choose another --out.`);
  }
  const workspace = io.model.createWorkspace(flags.project === undefined ? {} : { project: flags.project });
  const out = writeText(io, { target, sourceFile: null, inPlace: false, force: flags.force === true, text: JSON.stringify(workspace, null, 2) + '\n' });
  return {
    json: { ok: true, command: 'init', applied: true, file: out, revision: workspace.revision, workspace },
    text: `Created ${out} (${workspace.tasks.length} tasks, revision ${workspace.revision}).\n`,
  };
}

function commandList(io, flags) {
  const source = readWorkspaceFile(io, flags.file);
  const wantedStatus = flags.status === undefined ? null : normalizeStatus(flags.status);
  let tasks = source.workspace.tasks;
  if (flags.all !== true) tasks = tasks.filter(task => !task.archived);
  if (wantedStatus) tasks = tasks.filter(task => task.status === wantedStatus);
  if (flags.workstream !== undefined) {
    const wanted = String(flags.workstream).trim().toLowerCase();
    tasks = tasks.filter(task => String(task.workstream).toLowerCase() === wanted);
  }
  const summaries = tasks.map(task => ({
    id: task.id,
    title: task.title,
    status: task.status,
    workstream: task.workstream,
    category: task.category,
    subcategory: task.subcategory,
    priority: task.priority,
    size: task.size,
    depends_on: task.depends_on,
    when: task.when,
    archived: task.archived === true,
  }));
  const lines = ['ID\tSTATUS\tPRIORITY\tSIZE\tTITLE'];
  for (const task of summaries) {
    lines.push([
      task.id,
      task.status,
      task.priority || '-',
      task.size || '-',
      task.title + (task.archived ? ' [archived]' : ''),
    ].join('\t'));
  }
  return {
    json: {
      ok: true,
      command: 'list',
      file: source.file,
      project: source.workspace.project,
      revision: source.workspace.revision,
      count: summaries.length,
      tasks: summaries,
    },
    text: lines.join('\n') + '\n',
  };
}

function commandInspect(io, id, flags) {
  const source = readWorkspaceFile(io, flags.file);
  const task = source.workspace.tasks.find(item => item.id === id);
  if (!task) throw new Error(`Task ${id} was not found in ${source.file}.`);
  const related = {
    measurements: source.workspace.measurements.filter(item => item.source_ref === id),
    costs: source.workspace.costs.filter(item => item.source_ref === id),
  };
  const fields = ['status', 'workstream', 'category', 'subcategory', 'priority', 'size', 'depends_on', 'next_action', 'evidence', 'blocker', 'reason', 'when'];
  const lines = [`${task.id}: ${task.title}`];
  for (const field of fields) if (task[field]) lines.push(`${field.replace(/_/g, ' ')}: ${task[field]}`);
  if (task.archived) lines.push('archived: yes');
  if (related.measurements.length) lines.push(`measurements: ${related.measurements.map(item => item.id || item.label || 'record').join(', ')}`);
  if (related.costs.length) lines.push(`costs: ${related.costs.map(item => item.id || item.label || 'record').join(', ')}`);
  return {
    json: {
      ok: true,
      command: 'inspect',
      file: source.file,
      project: source.workspace.project,
      revision: source.workspace.revision,
      task,
      archived: task.archived === true,
      related,
    },
    text: lines.join('\n') + '\n',
  };
}

function commandValidate(io, flags) {
  const file = path.resolve(io.cwd, flags.file || DEFAULT_WORKSPACE);
  try {
    const source = readWorkspaceFile(io, flags.file);
    const { workspace } = source;
    const archived = workspace.tasks.filter(task => task.archived).length;
    const counts = {
      tasks: workspace.tasks.length,
      archived,
      measurements: workspace.measurements.length,
      costs: workspace.costs.length,
      gate: workspace.gate.length,
      history: workspace.history.length,
    };
    return {
      json: {
        ok: true,
        command: 'validate',
        valid: true,
        file: source.file,
        project: workspace.project,
        revision: workspace.revision,
        counts,
        errors: [],
      },
      text: `Valid workspace: ${counts.tasks} tasks (${archived} archived), ${counts.measurements} measurements, ${counts.costs} costs, ${counts.gate} gate records.\n`,
    };
  } catch (error) {
    return {
      exitCode: 1,
      json: { ok: false, command: 'validate', valid: false, file, errors: [error.message] },
      text: '',
      stderr: `reifold: ${error.message}\n`,
    };
  }
}

function commandImport(io, filename, flags) {
  const target = applyTarget(io, flags);
  const mode = flags.mode === undefined ? 'merge' : String(flags.mode);
  if (mode !== 'merge' && mode !== 'restore') throw new UsageError('import --mode must be merge or restore.');
  const source = readWorkspaceFile(io, flags.file);
  const absolute = path.resolve(io.cwd, filename);
  let text;
  try {
    text = fs.readFileSync(absolute, 'utf8');
  } catch (error) {
    throw new Error(`Cannot read ${absolute}: ${error.code === 'ENOENT' ? 'file not found' : error.message}`);
  }
  let preview;
  try {
    preview = io.model.previewImport(path.basename(absolute), text, source.workspace, mode);
  } catch (error) {
    throw new Error(`${absolute}: ${error.message}`);
  }
  const from = source.workspace.revision;
  if (preview.errors.length || !preview.workspace) {
    return {
      exitCode: 1,
      json: {
        ok: false,
        command: 'import',
        applied: false,
        dryRun: true,
        mode,
        file: source.file,
        source: absolute,
        added: preview.added,
        updated: preview.updated,
        errors: preview.errors,
        warnings: preview.warnings,
      },
      text: '',
      stderr: preview.errors.map(message => `reifold: ${message}\n`).join(''),
    };
  }
  let out = null;
  if (target) out = writeWorkspace(io, target, source.file, preview.workspace, flags, source.text);
  const to = preview.workspace.revision;
  const summary = `${preview.added} added, ${preview.updated} updated`;
  const warnings = preview.warnings.map(message => `warning: ${message}\n`).join('');
  const summaryText = target
    ? `Import applied (${mode}): ${summary}. Revision ${from} to ${to}. Wrote ${out}.\n${warnings}`
    : `Import preview (${mode}): ${summary}. Revision ${from} to ${to} (not saved). Add --apply --out <file> or --apply --in-place to write.\n${warnings}`;
  return {
    json: {
      ok: true,
      command: 'import',
      applied: Boolean(target),
      dryRun: !target,
      mode,
      file: source.file,
      source: absolute,
      out,
      added: preview.added,
      updated: preview.updated,
      revision: { from, to },
      errors: [],
      warnings: preview.warnings,
      workspace: preview.workspace,
    },
    text: summaryText,
  };
}

function commandCreate(io, flags) {
  const target = applyTarget(io, flags);
  if (!flags.id) throw new UsageError('create needs --id.');
  const task = taskFromFlags(flags);
  if (!String(task.title || '').trim()) throw new UsageError('create needs --title.');
  if (flags.status !== undefined) task.status = flags.status;
  task.id = String(flags.id);
  const source = readWorkspaceFile(io, flags.file);
  const next = io.model.applyCommand(source.workspace, { type: 'create', id: task.id, task, actor: flags.actor });
  const created = next.tasks.find(item => item.id === task.id);
  const change = { type: 'create', id: created.id, status: created.status, title: created.title };
  return commit(io, 'create', flags, target, source, next, change, `Created ${created.id} in ${created.status}: ${created.title}.`);
}

function commandEdit(io, id, flags) {
  const target = applyTarget(io, flags);
  const task = taskFromFlags(flags);
  if (!Object.keys(task).length) throw new UsageError('edit needs at least one field flag, such as --title or --next-action.');
  const source = readWorkspaceFile(io, flags.file);
  const next = io.model.applyCommand(source.workspace, { type: 'edit', id, task, actor: flags.actor });
  const change = { type: 'edit', id, fields: Object.keys(task) };
  return commit(io, 'edit', flags, target, source, next, change, `Updated ${id} (${change.fields.join(', ')}).`);
}

function commandMove(io, id, flags) {
  const target = applyTarget(io, flags);
  if (!flags.status) throw new UsageError('move needs --status.');
  const wanted = normalizeStatus(flags.status);
  const source = readWorkspaceFile(io, flags.file);
  const previous = source.workspace.tasks.find(item => item.id === id);
  const next = io.model.applyCommand(source.workspace, { type: 'move', id, status: wanted, beforeId: flags.before, actor: flags.actor });
  const moved = next.tasks.find(item => item.id === id);
  const change = { type: 'move', id, from: previous ? previous.status : null, to: moved.status, beforeId: flags.before || null };
  return commit(io, 'move', flags, target, source, next, change, `Moved ${id} to ${moved.status}.`);
}

function commandArchive(io, id, flags) {
  const target = applyTarget(io, flags);
  const source = readWorkspaceFile(io, flags.file);
  const task = source.workspace.tasks.find(item => item.id === id);
  if (!task) throw new Error(`Task ${id} was not found in ${source.file}.`);
  const restoring = flags.unarchive === true;
  if (restoring && !task.archived) throw new Error(`${id} is not archived.`);
  if (!restoring && task.archived) throw new Error(`${id} is already archived. Pass --unarchive to restore it.`);
  const next = io.model.applyCommand(source.workspace, { type: 'archive', id, actor: flags.actor });
  const change = { type: restoring ? 'unarchive' : 'archive', id };
  return commit(io, 'archive', flags, target, source, next, change, `${restoring ? 'Restored' : 'Archived'} ${id}.`);
}

function commandSettings(io, flags) {
  const target = applyTarget(io, flags);
  const preferences = {};
  const changed = [];
  for (const key of PREFERENCE_KEYS) {
    if (flags[key] === undefined) continue;
    preferences[key] = String(flags[key]);
    changed.push(key);
  }
  if (flags.project === undefined && !changed.length) {
    throw new UsageError(`settings needs at least one of --project or --${PREFERENCE_KEYS.join(', --')}.`);
  }
  const source = readWorkspaceFile(io, flags.file);
  const next = io.model.applyCommand(source.workspace, { type: 'settings', preferences, project: flags.project, actor: flags.actor });
  const change = {
    type: 'settings',
    preferences,
    project: flags.project === undefined ? null : String(flags.project),
  };
  const message = flags.project === undefined
    ? 'Updated workspace settings.'
    : `Updated workspace settings and renamed the project to ${next.project}.`;
  return commit(io, 'settings', flags, target, source, next, change, message);
}

function commandRenameWorkstream(io, oldName, flags) {
  const target = applyTarget(io, flags);
  if (!flags.to) throw new UsageError('rename-workstream needs --to <new name>.');
  const from = String(oldName).trim();
  const to = String(flags.to).trim();
  const source = readWorkspaceFile(io, flags.file);
  const count = source.workspace.tasks.filter(task => task.workstream === from).length;
  const next = io.model.applyCommand(source.workspace, { type: 'rename-workstream', from, to, actor: flags.actor });
  const change = { type: 'rename-workstream', from, to, tasks: count };
  return commit(io, 'rename-workstream', flags, target, source, next, change, `Renamed workstream ${from} to ${to} (${count} tasks).`);
}

function commandExport(io, flags) {
  const source = readWorkspaceFile(io, flags.file);
  const csv = io.model.exportCSV(source.workspace);
  let out = null;
  if (flags.out !== undefined) {
    if (path.resolve(io.cwd, flags.out) === source.file) {
      throw new Error('Refusing to write CSV over the workspace file. Choose a different --out.');
    }
    out = writeText(io, {
      target: flags.out,
      sourceFile: source.file,
      inPlace: flags['in-place'] === true,
      force: flags.force === true,
      text: csv + '\r\n',
    });
  }
  const count = source.workspace.tasks.filter(task => !task.archived).length;
  return {
    json: { ok: true, command: 'export', file: source.file, out, count, csv },
    text: out ? `Wrote ${count} tasks to ${out}.\n` : csv + '\n',
  };
}

module.exports = { run, parseArgs, USAGE, DEFAULT_WORKSPACE };

if (require.main === module) {
  process.exitCode = run(process.argv.slice(2));
}
