(async () => {
  'use strict';

  const { STATUSES, createWorkspace, applyCommand, previewImport, exportCSV } = window.ReifoldModel;
  const { renderInsights, renderActivity, renderSettings } = window.ReifoldViews;
  const $ = id => document.getElementById(id);
  const main = $('main'), details = $('details'), controls = $('controls'), toolbar = $('toolbar');
  const wantsSnapshot = location.protocol === 'file:' || new URLSearchParams(location.search).get('snapshot') === 'local';
  const storageKey = wantsSnapshot ? 'reifold.workspace.snapshot.v1' : 'reifold.workspace.v1';
  const destinations = [
    ['board', 'Board', 'board'], ['insights', 'Insights', 'chart'],
    ['activity', 'Activity', 'history'], ['settings', 'Settings', 'settings'],
  ];
  const esc = value => String(value ?? '').replace(/[&<>"']/g, char => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;',
  })[char]);
  const icon = name => `<svg class="icon" aria-hidden="true" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><use href="#icon-${esc(name)}"></use></svg>`;
  const button = (action, label, glyph, text = false, css = '', attributes = '') =>
    `<button type="button" class="${text ? 'action-button' : 'icon-button'} ${css}" data-action="${action}" aria-label="${esc(label)}" title="${esc(label)}" ${attributes}>${icon(glyph)}${text ? `<span>${esc(label)}</span>` : ''}</button>`;
  const labelOf = id => STATUSES.find(status => status.id === id)?.label || id;
  const taskById = id => workspace.tasks.find(task => task.id === id);
  const taskLink = id => `#task=${encodeURIComponent(id)}`;
  const state = {
    view: 'board', lane: 'progress', insights: 'overview', settings: 'appearance',
    filter: { query: '', workstream: '', status: '', archived: false },
    completeExpanded: false, showSearch: false, importMode: 'merge',
  };
  let workspace, startupError = '', storageIssue = '', undoEntry, pendingImport, toastTimer, searchTimer, dragged;
  let focusBeforeDetails, storedSnapshot, corruptSnapshot;
  const cloudConfig = JSON.parse($('cloud-config').textContent);
  const cloudEnabled = !wantsSnapshot && Boolean(cloudConfig.url && cloudConfig.publishableKey);
  const cloudModeKey = 'reifold.cloud.active';
  let cloud, cloudWorkspace, localWorkspace, cloudBusy = false;

  try {
    storedSnapshot = localStorage.getItem(storageKey);
    if (storedSnapshot !== null) workspace = createWorkspace(JSON.parse(storedSnapshot));
  } catch (error) {
    corruptSnapshot = storedSnapshot ?? undefined;
    storageIssue = corruptSnapshot !== undefined
      ? 'The saved workspace could not be opened. Download the original data before replacing it.'
      : 'Browser storage is unavailable. Export a backup before leaving this page.';
  }
  if (!workspace && wantsSnapshot) {
    await new Promise(resolve => {
      const script = document.createElement('script');
      script.src = 'workspace.local.js';
      script.addEventListener('load', resolve, { once: true });
      script.addEventListener('error', () => {
        startupError = 'No local snapshot was found. Import a workspace backup or start with a new task.';
        resolve();
      }, { once: true });
      document.head.append(script);
    });
  }
  if (!workspace) {
    try { workspace = createWorkspace(window.ReifoldSeed); }
    catch (error) {
      workspace = createWorkspace();
      startupError = `Could not read the workspace snapshot: ${error.message}`;
    }
  }

  function notify(message, canUndo = false) {
    const toast = $('toast');
    clearTimeout(toastTimer);
    $('announcements').textContent = message;
    toast.innerHTML = `<span>${esc(message)}</span>${canUndo ? '<button type="button" class="action-button" data-action="undo">Undo</button>' : ''}${button('dismiss-toast', 'Dismiss message', 'close')}`;
    toast.hidden = false;
    if (!canUndo) toastTimer = setTimeout(() => { toast.hidden = true; }, 6500);
  }

  function reportError(message) {
    const dialog = controls.open ? controls : details.open ? details : null;
    if (!dialog) { notify(message); return; }
    let notice = dialog.querySelector('[data-dialog-error]');
    if (!notice) {
      notice = document.createElement('p');
      notice.className = 'notice';
      notice.dataset.dialogError = '';
      notice.setAttribute('role', 'alert');
      dialog.querySelector('.detail-head').after(notice);
    }
    notice.textContent = message;
  }

  async function commit(next, message, canUndo = false, render = true) {
    if (cloudBusy) return false;
    if (cloudWorkspace) {
      if (!await cloudOperation('Saving cloud workspace…', async () => {
        cloudWorkspace.version = await cloud.save(cloudWorkspace.userId, next, cloudWorkspace.version);
      })) return false;
    } else if (!saveLocally(next)) {
      return false;
    }
    const hadUndo = Boolean(undoEntry);
    if (canUndo) undoEntry = { workspace, revision: next.revision, restoresBackup: canUndo === 'restore' };
    else if (next.revision !== workspace.revision) undoEntry = undefined;
    workspace = next;
    if (render) renderAll(true);
    const issue = cloudWorkspace ? '' : storageIssue;
    if (message || issue) notify(issue ? `${message || 'Updated in this tab.'} ${issue}` : message, canUndo);
    else if (hadUndo && !undoEntry) $('toast').hidden = true;
    return true;
  }

  function saveLocally(next) {
    if (corruptSnapshot !== undefined) {
      reportError('Recover or replace the unreadable workspace before making changes.');
      return false;
    }
    try {
      const actual = localStorage.getItem(storageKey);
      if (storedSnapshot !== undefined && actual !== storedSnapshot) {
        reportError('This workspace changed in another tab. Reload before making more changes.');
        return false;
      }
      const serialized = JSON.stringify(next);
      localStorage.setItem(storageKey, serialized);
      storedSnapshot = serialized;
      storageIssue = '';
    } catch {
      storageIssue = 'Browser storage is unavailable. Export a backup before leaving this page.';
    }
    return true;
  }

  function setBoardPreference(preferences) {
    return commit({ ...workspace, preferences: { ...workspace.preferences, ...preferences } }, '', false, false);
  }

  async function change(command, message, options = {}) {
    try {
      return await commit(applyCommand(workspace, command), message, options.undo, options.render !== false);
    } catch (error) {
      reportError(error.message);
      return false;
    }
  }

  function renderShell() {
    const prefs = workspace.preferences;
    for (const key of ['theme', 'accent', 'text', 'motion']) document.documentElement.dataset[key] = prefs[key];
    document.body.dataset.rail = prefs.rail;
    const namedAfterApp = workspace.project.toLowerCase() === 'reifold';
    document.title = namedAfterApp ? 'ReiFold' : `${workspace.project} · ReiFold`;
    const expanded = prefs.rail === 'expanded';
    const railLabel = expanded ? 'Collapse sidebar' : 'Expand sidebar';
    $('rail-header').innerHTML = `<a href="#board" data-view="board" class="brand" aria-label="ReiFold board"><span class="brand-mark" aria-hidden="true">${icon('board')}</span><span class="rail-label">ReiFold</span></a>
      ${button('rail', railLabel, expanded ? 'sidebar' : 'sidebar-open', false, 'rail-toggle', `aria-expanded="${expanded}" aria-controls="rail-links"`)}`;
    const nav = ([id, label, glyph]) => `<a class="nav-item" href="#${id}" data-view="${id}" aria-label="${label}" title="${label}"${state.view === id ? ' aria-current="page"' : ''}>${icon(glyph)}<span class="rail-label">${label}</span></a>`;
    $('rail-links').innerHTML = destinations.slice(0, -1).map(nav).join('');
    $('rail-footer').innerHTML = nav(destinations.at(-1));
    $('phone-nav').innerHTML = destinations.map(nav).join('');
    const inBoard = state.view === 'board';
    const heading = inBoard ? workspace.project : destinations.find(([id]) => id === state.view)[1];
    const mode = cloudWorkspace ? '<span class="topbar-subtitle">Supabase workspace</span>' : '';
    $('topbar').innerHTML = `<div class="topbar-heading"><h1>${esc(heading)}</h1>${mode}</div>
      ${inBoard ? `<div class="topbar-actions">${button('search', 'Search tasks', 'search')} ${button('new', 'New task', 'add', true, 'primary')}</div>` : ''}`;
  }

  function renderToolbar() {
    toolbar.hidden = state.view !== 'board';
    if (toolbar.hidden) return;
    const { query, workstream, status, archived } = state.filter;
    const active = [workstream, status, archived].filter(Boolean).length;
    const list = workspace.preferences.layout === 'list';
    toolbar.innerHTML = `<div class="tool-group">
      <span class="view-name">${list ? 'Task list' : 'Kanban board'}</span>
      <div class="view-switch" role="group" aria-label="Layout">
        ${button('layout-board', 'Board view', 'board', false, '', `aria-pressed="${!list}"`)}
        ${button('layout-list', 'List view', 'list', false, '', `aria-pressed="${list}"`)}
      </div>
      <div class="filter-control">${button('filters', 'Filters', 'filter', false, '', 'aria-haspopup="dialog"')}${active ? `<span class="filter-count" aria-hidden="true">${active}</span>` : ''}</div>
    </div>
    ${state.showSearch ? `<div class="search-box">${icon('search')}<label class="sr-only" for="task-search">Search tasks</label><input id="task-search" type="search" value="${esc(query)}" placeholder="Search by title, ID, or workstream" autocomplete="off">${button('close-search', 'Close search', 'close')}</div>` : ''}
    <div class="active-filters" role="group" aria-label="Active filters">
      ${workstream ? button('clear-workstream', workstream, 'close', true, 'filter-chip') : ''}
      ${status ? button('clear-status', labelOf(status), 'close', true, 'filter-chip') : ''}
      ${archived ? button('clear-archived', 'Archived only', 'close', true, 'filter-chip') : ''}
    </div>`;
  }

  function visibleTasks() {
    const { query, workstream, status, archived } = state.filter;
    const terms = query.trim().toLowerCase().split(/\s+/).filter(Boolean);
    return workspace.tasks.filter(task => {
      if (Boolean(task.archived) !== archived || (workstream && task.workstream !== workstream) || (status && task.status !== status)) return false;
      if (!terms.length) return true;
      const haystack = `${task.id} ${task.title} ${task.workstream} ${task.category} ${task.next_action} ${task.blocker}`.toLowerCase();
      return terms.every(term => haystack.includes(term));
    });
  }

  function taskCard(task, list = false) {
    const summary = task.blocker || task.next_action || task.remaining;
    return `<article class="${list ? 'task-row' : 'task-card'}" data-card="${esc(task.id)}"${list || task.archived ? '' : ' draggable="true"'}>
      <a class="task-link" href="${esc(taskLink(task.id))}" data-task="${esc(task.id)}">
        <span class="task-meta"><span class="task-id">${esc(task.id)}</span><span class="task-workstream">${esc(task.workstream)}</span>${task.priority ? `<span class="badge">${esc(task.priority.toUpperCase())}</span>` : ''}${task.archived ? '<span class="badge">Archived</span>' : ''}</span>
        <strong class="task-title">${esc(task.title)}</strong>
        ${summary ? `<span class="task-summary${task.blocker ? ' has-blocker' : ''}">${task.blocker ? `${icon('blocked')}<span class="sr-only">Blocker: </span>` : ''}${esc(summary)}</span>` : ''}
      </a>
    </article>`;
  }

  function laneBody(id, tasks) {
    if (!tasks.length) {
      const { query, status, workstream, archived } = state.filter;
      const message = query || status || workstream ? 'No matching tasks.' : archived ? 'No archived tasks.' : 'No tasks in this lane.';
      return `<p class="empty lane-empty">${message}</p>`;
    }
    const canToggle = id === 'done' && tasks.length > 5;
    const compactCompleted = canToggle && !state.completeExpanded;
    const shown = compactCompleted ? tasks.slice(-5) : tasks;
    return shown.map(task => taskCard(task)).join('') +
      (canToggle ? `<button type="button" class="action-button lane-more" data-action="expand-completed" aria-expanded="${!compactCompleted}">${compactCompleted ? `Show all ${tasks.length} completed` : 'Show recent completed'} ${icon('chevron')}</button>` : '');
  }

  function getLanes(tasks) {
    return STATUSES.filter(({ id }) => id !== 'deferred' || state.lane === id || state.filter.status === id ||
      tasks.some(task => task.status === id));
  }

  function renderBoard(preserveScroll = false) {
    const storageAlert = cloudWorkspace ? '' : startupError || storageIssue;
    const positions = preserveScroll ? new Map([...main.querySelectorAll('.lane-body')].map(node => [node.dataset.dropzone, node.scrollTop])) : new Map();
    const tasks = visibleTasks();
    const lanes = getLanes(tasks);
    const shownLanes = state.filter.status ? lanes.filter(({ id }) => id === state.filter.status) : lanes;
    const listView = workspace.preferences.layout === 'list';
    const grouped = new Map(STATUSES.map(({ id }) => [id, tasks.filter(task => task.status === id)]));
    const notice = storageAlert ? `<p class="notice" role="alert">${icon('info')} ${esc(storageAlert)}</p>` : '';
    const starter = workspace.tasks.length ? '' : `<section class="panel"><h2>Start a board</h2>
      <p>Create a task or import an existing workspace file.</p>
      ${button('import', 'Import tasks', 'import', true)}</section>`;
    if (listView) {
      main.innerHTML = `${notice}${starter}<section class="list-view" aria-label="Task list">${shownLanes.map(({ id, label }) => {
        const group = grouped.get(id);
        return `<section class="list-lane"><h2>${icon(id)} ${label} <span class="badge">${group.length}</span></h2>
          ${group.map(task => taskCard(task, true)).join('') || '<p class="empty">No matching tasks.</p>'}</section>`;
      }).join('')}</section>`;
      return tasks.length;
    }
    if (state.filter.status) state.lane = state.filter.status;
    if (!lanes.some(({ id }) => id === state.lane)) state.lane = 'progress';
    const index = lanes.findIndex(({ id }) => id === state.lane);
    const neighbor = lanes[index + 1]?.id || lanes[index - 1]?.id;
    main.innerHTML = `${notice}${starter}<section class="board-view" aria-label="Kanban board">
      <div class="board-head">
        <div class="status-switch" role="group" aria-label="Status lanes">
          ${lanes.map(({ id, label }) => `<button type="button" class="action-button" data-lane="${id}" aria-pressed="${state.lane === id}">${icon(id)}<span>${label}</span><span class="badge">${grouped.get(id).length}</span></button>`).join('')}
        </div>
      </div>
      <div class="lanes" data-lane-count="${shownLanes.length}">${shownLanes.map(({ id, label }) => `
        <section class="lane" id="lane-${id}" data-status="${id}" data-selected="${id === state.lane}" data-neighbor="${id === neighbor}" aria-labelledby="title-${id}">
          <div class="lane-head" data-dropzone="${id}"><h2 id="title-${id}">${icon(id)}<span>${label}</span><span class="badge lane-count">${grouped.get(id).length}</span></h2>
          ${state.filter.archived ? '' : button('new', `New task in ${label}`, 'add', false, 'lane-add', `data-status="${id}"`)}</div>
          <div class="lane-body" data-dropzone="${id}">${laneBody(id, grouped.get(id))}</div>
        </section>`).join('')}</div></section>`;
    for (const [id, top] of positions) {
      const lane = main.querySelector(`.lane-body[data-dropzone="${id}"]`);
      if (lane) lane.scrollTop = top;
    }
    return tasks.length;
  }

  function renderChangedLanes(statuses) {
    if (state.view !== 'board' || workspace.preferences.layout !== 'board' || state.filter.status || (!cloudWorkspace && storageIssue)) {
      renderAll();
      return;
    }
    const tasks = visibleTasks();
    const lanes = getLanes(tasks);
    if (main.querySelectorAll('.lane').length !== lanes.length) { renderBoard(true); return; }
    for (const id of statuses) {
      const lane = $(`lane-${id}`);
      if (!lane) continue;
      const items = tasks.filter(task => task.status === id);
      const body = lane.querySelector('.lane-body');
      const top = body.scrollTop;
      body.innerHTML = laneBody(id, items);
      body.scrollTop = top;
      lane.querySelector('.lane-count').textContent = items.length;
      const switchCount = main.querySelector(`[data-lane="${id}"] .badge`);
      if (switchCount) switchCount.textContent = items.length;
    }
  }

  function renderMain(preserveScroll = false) {
    if (state.view === 'board') renderBoard(preserveScroll);
    if (state.view === 'insights') main.innerHTML = renderInsights(workspace, state.insights, esc, icon);
    if (state.view === 'activity') main.innerHTML = renderActivity(workspace, esc, icon);
    if (state.view === 'settings') {
      main.innerHTML = renderSettings(workspace, state.settings, esc, icon, Boolean(cloudWorkspace));
      if (state.settings === 'data' && cloudEnabled) {
        main.querySelector('[role="tabpanel"]').insertAdjacentHTML('afterbegin', renderStorageMode());
      }
    }
    if (!cloudWorkspace && corruptSnapshot !== undefined) main.insertAdjacentHTML('afterbegin',
      `<section class="panel"><h2>Recover saved data</h2><p>The saved workspace could not be opened.</p>
      ${button('download-recovery', 'Download original', 'export', true)}
      ${button('review-recovery', 'Replace saved workspace', 'restore', true)}</section>`);
  }

  function renderAll(preserveScroll = false) {
    renderShell();
    renderToolbar();
    renderMain(preserveScroll);
  }

  function renderStorageMode() {
    const actions = cloudWorkspace
      ? `${button('cloud-reload', 'Reload cloud workspace', 'restore', true)}
         ${button('use-local', 'Use local workspace', 'board', true)}
         ${button('cloud-sign-out', 'Sign out', 'close', true)}`
      : button('use-cloud', 'Use Supabase workspace', 'settings', true);
    return `<section class="panel"><h2>Storage mode</h2>
      <p>Active workspace: <strong>${cloudWorkspace ? 'Supabase' : 'Local files'}</strong>. Switching storage keeps the two workspaces separate.</p>
      <div class="form-actions">${actions}</div></section>`;
  }

  async function cloudOperation(message, run) {
    if (cloudBusy) return false;
    cloudBusy = true;
    const dialog = controls.open ? controls : details.open ? details : null;
    const status = dialog ? document.createElement('p') : $('cloud-status');
    if (dialog) {
      dialog.querySelector('[data-dialog-error]')?.remove();
      status.className = 'notice';
      status.setAttribute('role', 'status');
      dialog.querySelector('.detail-head').after(status);
    }
    status.hidden = false;
    status.textContent = message;
    try {
      await run();
      return true;
    } catch (error) {
      reportError(error.message || 'The cloud workspace could not be reached.');
      return false;
    } finally {
      cloudBusy = false;
      if (dialog) status.remove();
      else { status.hidden = true; status.textContent = ''; }
    }
  }

  function rememberCloud(userId) {
    try {
      if (userId) sessionStorage.setItem(cloudModeKey, userId);
      else sessionStorage.removeItem(cloudModeKey);
    } catch {
      // Switching still works for the current page without session storage.
    }
  }

  function resetWorkspaceView() {
    pendingImport = undoEntry = undefined;
    $('toast').hidden = true;
    clearTimeout(searchTimer);
    Object.assign(state.filter, { query: '', workstream: '', status: '', archived: false });
    Object.assign(state, { lane: 'progress', completeExpanded: false, showSearch: false });
    if (controls.open) controls.close();
    renderAll();
    main.focus({ preventScroll: true });
  }

  async function loadCloud(session) {
    const userId = session.user.id;
    const row = await cloud.load(userId);
    const loaded = row ? createWorkspace(row.workspace) : createWorkspace();
    if (!cloudWorkspace) localWorkspace = workspace;
    cloudWorkspace = { userId, version: row?.version ?? null };
    workspace = loaded;
    rememberCloud(userId);
    resetWorkspaceView();
  }

  async function useCloud(credentials) {
    if (!cloudEnabled || cloudWorkspace) return false;
    return cloudOperation('Opening Supabase workspace…', async () => {
      cloud ??= await window.ReifoldCloud.create(cloudConfig);
      const session = credentials
        ? await cloud.signIn(credentials.email, credentials.password)
        : await cloud.getSession();
      if (session) await loadCloud(session);
      else if (credentials) throw new Error('Sign-in did not return a session.');
      else showControls('Sign in to ReiFold', `<form class="detail-body" data-form="cloud-sign-in">
        <p>Use the email and password set up for your ReiFold workspace.</p>
        <div class="form-grid">
          <label>Email<input name="email" type="email" autocomplete="username" required></label>
          <label>Password<input name="password" type="password" autocomplete="current-password" required></label>
        </div>
        <footer class="dialog-actions"><button type="submit" class="action-button primary">Sign in</button></footer></form>`);
    });
  }

  function useLocal() {
    rememberCloud();
    cloudWorkspace = undefined;
    workspace = localWorkspace;
    localWorkspace = undefined;
    try {
      const actual = localStorage.getItem(storageKey);
      if (actual !== storedSnapshot) location.reload();
    } catch {
      // The in-memory local copy remains available for export.
    }
    resetWorkspaceView();
  }

  function setHash(hash, replace = false, routeState = null) {
    if (location.hash === hash) return;
    try { history[replace ? 'replaceState' : 'pushState'](routeState, '', hash); }
    catch { location.hash = hash; }
  }

  function go(view, updateHash = true) {
    if (details.open) {
      delete details.dataset.taskId;
      details.close();
    }
    if (controls.open) controls.close();
    state.view = view;
    if (updateHash) setHash(`#${view}`);
    renderAll();
    main.focus({ preventScroll: true });
  }

  function selectOptions(options, selection) {
    return options.map(([value, label]) => `<option value="${esc(value)}"${selection === value ? ' selected' : ''}>${esc(label)}</option>`).join('');
  }

  function setDetail(contents) {
    if (!details.open) focusBeforeDetails = document.activeElement;
    details.innerHTML = contents;
    if (!details.open) details.showModal();
    else details.querySelector('[data-action="close-detail"]')?.focus();
  }

  function detailHead(title, eyebrow = '') {
    return `<header class="detail-head"><div>${eyebrow ? `<p class="detail-eyebrow">${esc(eyebrow)}</p>` : ''}<h2 id="detail-title">${esc(title)}</h2></div>${button('close-detail', 'Close task details', 'close')}</header>`;
  }

  function openTask(id, updateHash = true) {
    const task = taskById(id);
    if (!task) { reportError(`Task ${id} was not found in this workspace.`); return; }
    details.dataset.taskId = id;
    if (updateHash) {
      const currentIsTask = location.hash.startsWith('#task=');
      setHash(taskLink(id), currentIsTask, currentIsTask ? history.state : { reifoldTask: true });
    }
    const values = [
      ['Next action', task.next_action], ['Blocker', task.blocker], ['Description', task.description],
      ['Done so far', task.done_so_far], ['Remaining', task.remaining], ['Evidence', task.evidence], ['Reason', task.reason],
    ];
    const deps = task.depends_on.split(/[,\n]/).map(id => id.trim()).filter(Boolean);
    const events = workspace.history.filter(event => event.id === id).slice().reverse();
    setDetail(`${detailHead(task.title, `${task.id} · ${task.workstream}`)}
      <div class="detail-actions">
        ${task.archived ? '<span class="badge">Archived</span>' : `<label class="move-control">${icon('move')}<span>Move to</span>
          <select id="move-task" aria-label="Move task to status">${selectOptions(STATUSES.map(({ id, label }) => [id, label]), task.status)}</select></label>`}
        ${task.archived ? '' : button('edit', 'Edit task', 'edit')}
        ${button('copy', 'Copy task link', 'link')}
        ${button('archive', task.archived ? 'Restore task' : 'Archive task', 'archive')}
      </div>
      <div class="detail-body">
        ${[task.category, task.subcategory, task.priority, task.size, task.when].some(Boolean) ? `<div class="detail-meta">${[task.category, task.subcategory, task.priority, task.size, task.when].filter(Boolean).map(value => `<span class="badge">${esc(value)}</span>`).join('')}</div>` : ''}
        ${values.filter(([, value]) => value).map(([name, value]) => `<section><h3>${name}</h3><p class="prose-text">${esc(value)}</p></section>`).join('')}
        ${deps.length ? `<section><h3>Dependencies</h3><ul>${deps.map(dep => `<li>${taskById(dep) ? `<a href="${esc(taskLink(dep))}" data-task="${esc(dep)}">${esc(dep)}</a>` : esc(dep)}</li>`).join('')}</ul></section>` : ''}
        ${undoEntry?.revision === workspace.revision ? `<button type="button" class="action-button" data-action="undo">${icon('restore')} Undo last change</button>` : ''}
        <section><h3>History</h3>${!task.history.length && !events.length ? '<p>No changes recorded for this task yet.</p>' : ''}
          ${task.history.map(item => `<div class="history-entry"><strong>${esc(item.title || 'Imported record')}</strong>${item.status ? ` · ${esc(labelOf(item.status))}` : ''}
          ${[['Notes', item.note], ['Progress', item.done_so_far], ['Remaining', item.remaining], ['Evidence', item.evidence], ['Time', item.when]]
            .filter(([, value]) => value).map(([label, value]) => `<p>${label}: ${esc(value)}</p>`).join('')}</div>`).join('')}
          ${events.map(item => `<div class="history-entry">${esc(activityLine(item))}${item.at ? ` <time datetime="${esc(item.at)}">${esc(displayTime(item.at))}</time>` : ''}</div>`).join('')}
        </section>
      </div>`);
  }

  function displayTime(at) {
    const date = new Date(at);
    return Number.isNaN(date.getTime()) ? at : date.toLocaleString();
  }

  function activityLine(item) {
    if (item.type === 'move') return `Moved from ${labelOf(item.from)} to ${labelOf(item.to)}`;
    return ({
      create: 'Created task', edit: 'Edited task', archive: 'Archived task', unarchive: 'Restored task',
      task_reordered: 'Reordered in its lane',
    })[item.type] || item.type;
  }

  function openEditor(task, initialStatus = 'todo') {
    if (!task) delete details.dataset.taskId;
    const fields = [
      ['description', 'Description'], ['next_action', 'Next action'], ['blocker', 'Blocker'],
      ['evidence', 'Evidence'], ['done_so_far', 'Done so far'], ['remaining', 'Remaining'], ['reason', 'Reason'],
    ];
    const small = [['workstream', 'Workstream'], ['category', 'Category'], ['subcategory', 'Subcategory'],
      ['depends_on', 'Dependencies (comma-separated IDs)'], ['priority', 'Priority'], ['size', 'Size'], ['area', 'Area'], ['when', 'Source time']];
    const workstreams = [...new Set(workspace.tasks.map(item => item.workstream))].sort();
    setDetail(`${detailHead(task ? 'Edit task' : 'New task', task?.id)}
      <form data-form="task" class="detail-body" data-edit="${Boolean(task)}">
        <div class="form-grid">
          ${task ? '' : `<label>Task ID<input name="id" required maxlength="100" pattern="\\S+" value="${esc(suggestId())}"></label>`}
          ${task ? '' : `<label>Status<select name="status">${selectOptions(STATUSES.map(({ id, label }) => [id, label]), initialStatus)}</select></label>`}
          <label class="span-full">Title<input name="title" required maxlength="300" value="${esc(task?.title)}" autofocus></label>
          ${small.map(([name, label]) => `<label>${label}<input name="${name}" value="${esc(task?.[name])}"${name === 'workstream' ? ' list="task-workstreams"' : ''}></label>`).join('')}
          <datalist id="task-workstreams">${workstreams.map(value => `<option value="${esc(value)}"></option>`).join('')}</datalist>
          ${fields.map(([name, label]) => `<label class="span-full">${label}<textarea name="${name}" rows="2">${esc(task?.[name])}</textarea></label>`).join('')}
        </div>
        <footer class="dialog-actions">${button('cancel-editor', 'Cancel', 'close', true)}<button class="action-button primary" type="submit">${icon('check')} ${task ? 'Save changes' : 'Create task'}</button></footer>
      </form>`);
    details.querySelector('[name="title"]').focus();
  }

  function suggestId() {
    let index = workspace.tasks.length + 1;
    while (taskById(`TASK-${index}`)) index += 1;
    return `TASK-${index}`;
  }

  async function moveTask(id, status, beforeId) {
    const task = taskById(id);
    if (!task) return;
    const sameLane = task.status === status;
    if (sameLane && !beforeId && workspace.tasks.filter(item => !item.archived && item.status === status).at(-1) === task) return;
    const message = sameLane ? `${id} reordered in ${labelOf(status)}.` : `${id} moved to ${labelOf(status)}.`;
    if (await change({ type: 'move', id, status, beforeId }, message, { undo: true, render: false })) {
      renderChangedLanes(new Set([task.status, status]));
      if (details.open) {
        openTask(id, false);
        $('move-task')?.focus();
      }
    } else if ($('move-task')) {
      $('move-task').value = task.status;
    }
  }

  function showControls(title, contents) {
    controls.innerHTML = `<header class="detail-head"><h2 id="controls-title">${esc(title)}</h2>${button('close-controls', 'Close', 'close')}</header>${contents}`;
    if (!controls.open) controls.showModal();
    else controls.querySelector('[data-action="close-controls"]')?.focus();
  }

  function openFilters() {
    const { workstream, status, archived } = state.filter;
    const workstreams = [...new Set(workspace.tasks.map(task => task.workstream))].sort();
    showControls('Board filters', `<form class="detail-body" data-form="filters"><div class="form-grid">
      <label>Workstream<select name="workstream">${selectOptions([['', 'All workstreams'], ...workstreams.map(value => [value, value])], workstream)}</select></label>
      <label>Status<select name="status">${selectOptions([['', 'All statuses'], ...STATUSES.map(({ id, label }) => [id, label])], status)}</select></label>
      <label class="checkbox-label"><input type="checkbox" name="archived"${archived ? ' checked' : ''}> Archived tasks only</label></div>
      <footer class="dialog-actions"><button class="action-button" type="button" data-action="reset-filters">Clear filters</button>
      <button class="action-button primary" type="submit">${icon('check')} Apply filters</button></footer></form>`);
  }

  function download(filename, type, text) {
    const url = URL.createObjectURL(new Blob([text], { type }));
    const link = document.createElement('a');
    link.href = url;
    link.download = filename;
    document.body.append(link);
    link.click();
    link.remove();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  }

  async function readImport(file, mode) {
    try {
      if (file.size > 12 * 1024 * 1024) throw new Error('Choose a file smaller than 12 MB.');
      const source = workspace;
      const content = await file.text();
      if (workspace !== source || cloudBusy) throw new Error('The workspace changed. Choose the file again.');
      const preview = previewImport(file.name, content, workspace, mode);
      pendingImport = { ...preview, source, mode };
      const title = mode === 'restore' ? 'Review restore' : 'Review import';
      const list = (label, items) => items.length ? `<section><h3>${label}</h3><ul>${items.map(item => `<li>${esc(item)}</li>`).join('')}</ul></section>` : '';
      showControls(title, `<div class="detail-body"><p><strong>${esc(file.name)}</strong></p>
        ${preview.workspace ? `<p>${mode === 'restore' ? `${preview.added} tasks in this backup.` : `${preview.added} task(s) added, ${preview.updated} updated.`}</p>
          ${cloudWorkspace ? '<p>Applying will upload these records to the signed-in Supabase workspace.</p>' : ''}
          ${mode === 'restore' ? '<p>This replaces the current workspace and preferences. Export a backup first if you need a separate copy.</p>' : ''}
          <p>Result: ${preview.workspace.measurements.length} measurements, ${preview.workspace.costs.length} send-cost records, ${preview.workspace.gate.length} release checks.</p>` : '<p>No workspace changes will be made.</p>'}
        ${list('Errors', preview.errors)}${list('Changes to review', preview.warnings)}
        <footer class="dialog-actions">${button('close-controls', 'Close', 'close', true)}
        ${preview.workspace ? button('apply-import', mode === 'restore' ? 'Restore backup' : 'Apply import', 'check', true, 'primary') : ''}</footer></div>`);
    } catch (error) { notify(`Unable to read file: ${error.message}`); }
  }

  function closeDetail() {
    details.close();
  }

  details.addEventListener('close', () => {
    delete details.dataset.taskId;
    if (location.hash.startsWith('#task=')) {
      if (history.state?.reifoldTask) history.back();
      else setHash(`#${state.view}`, true);
    }
    if (focusBeforeDetails?.isConnected && focusBeforeDetails !== document.body) focusBeforeDetails.focus();
    else if (focusBeforeDetails?.dataset.task) {
      const task = main.querySelector(`[data-task="${CSS.escape(focusBeforeDetails.dataset.task)}"]`);
      (task || main).focus({ preventScroll: true });
    } else main.focus({ preventScroll: true });
    focusBeforeDetails = undefined;
  });

  function route() {
    const hash = location.hash.slice(1);
    if (hash.startsWith('task=')) {
      try { openTask(decodeURIComponent(hash.slice(5)), false); }
      catch { notify('The task link could not be read.'); }
    } else if (hash === state.view && details.open) details.close();
    else if (destinations.some(([id]) => id === hash) && hash !== state.view) go(hash, false);
    else if (details.open && !hash) details.close();
  }

  function filterChanged(focusFilters = false) {
    renderToolbar();
    renderBoard();
    if (focusFilters) toolbar.querySelector('[data-action="filters"]')?.focus();
  }

  async function actions(action, target) {
    if (cloudBusy) return;
    const task = taskById(details.dataset.taskId);
    switch (action) {
      case 'rail':
        await setBoardPreference({ rail: workspace.preferences.rail === 'expanded' ? 'collapsed' : 'expanded' });
        renderShell();
        $('rail-header').querySelector('[data-action="rail"]').focus();
        break;
      case 'search':
        state.showSearch = true;
        renderToolbar();
        $('task-search').focus();
        break;
      case 'close-search':
        clearTimeout(searchTimer);
        state.showSearch = false;
        state.filter.query = '';
        filterChanged();
        $('topbar').querySelector('[data-action="search"]').focus();
        break;
      case 'filters': openFilters(); break;
      case 'close-controls': controls.close(); break;
      case 'layout-board':
      case 'layout-list':
        if (workspace.preferences.layout !== action.slice(7)) {
          await setBoardPreference({ layout: action.slice(7) });
          filterChanged();
          toolbar.querySelector(`[data-action="${action}"]`).focus();
        }
        break;
      case 'clear-workstream': state.filter.workstream = ''; filterChanged(true); break;
      case 'clear-status': state.filter.status = ''; filterChanged(true); break;
      case 'clear-archived': state.filter.archived = false; filterChanged(true); break;
      case 'reset-filters':
        Object.assign(state.filter, { workstream: '', status: '', archived: false });
        controls.close();
        filterChanged(true);
        break;
      case 'expand-completed': {
        state.completeExpanded = !state.completeExpanded;
        renderChangedLanes(['done']);
        if (!state.completeExpanded) {
          const body = $('lane-done')?.querySelector('.lane-body');
          if (body) body.scrollTop = 0;
        }
        $('title-done')?.setAttribute('tabindex', '-1');
        $('title-done')?.focus({ preventScroll: true });
        break;
      }
      case 'new': openEditor(null, target.dataset.status || (state.filter.status || 'todo')); break;
      case 'close-detail': closeDetail(); break;
      case 'cancel-editor': task ? openTask(task.id, false) : closeDetail(); break;
      case 'edit': if (task) openEditor(task); break;
      case 'copy': {
        if (!task) break;
        const url = new URL(taskLink(task.id), location.href).href;
        const fallback = () => {
          showControls('Task link', `<div class="detail-body"><label>Copy this link<input readonly value="${esc(url)}"></label></div>`);
          controls.querySelector('input').select();
        };
        if (navigator.clipboard?.writeText) navigator.clipboard.writeText(url).then(() => notify('Task link copied.'), fallback);
        else fallback();
        break;
      }
      case 'archive':
        if (task && await change({ type: 'archive', id: task.id }, `${task.id} ${task.archived ? 'restored' : 'archived'}.`, { undo: true })) closeDetail();
        break;
      case 'undo':
        if (undoEntry?.revision === workspace.revision) {
          const previous = undoEntry.workspace;
          const next = { ...previous, preferences: undoEntry.restoresBackup ? previous.preferences : workspace.preferences,
            revision: workspace.revision + 1, history: [
            ...(undoEntry.restoresBackup ? previous.history : workspace.history),
            { type: 'undo', title: 'Undid the last change', at: new Date().toISOString() },
          ] };
          if (await commit(next, 'Change undone.') && details.open) {
            if (taskById(details.dataset.taskId)) openTask(details.dataset.taskId, false);
            else closeDetail();
          }
        }
        break;
      case 'dismiss-toast': $('toast').hidden = true; break;
      case 'import':
      case 'restore':
        state.importMode = action === 'restore' ? 'restore' : 'merge';
        $('import-file').click();
        break;
      case 'apply-import':
        if (pendingImport?.workspace && pendingImport.source === workspace) {
          const next = pendingImport.workspace;
          const restored = pendingImport.mode === 'restore';
          const oldStartupError = startupError;
          startupError = '';
          if (await commit(next, restored ? 'Backup restored.' : 'Import applied.', restored ? 'restore' : true)) {
            controls.close();
            pendingImport = undefined;
            if (restored) {
              Object.assign(state.filter, { query: '', workstream: '', status: '', archived: false });
              state.showSearch = false;
              state.lane = 'progress';
              renderAll();
            }
            main.focus({ preventScroll: true });
          } else startupError = oldStartupError;
        } else {
          controls.close();
          notify('The workspace changed. Open the import again to review the latest changes.');
        }
        break;
      case 'export-json':
        download('reifold-backup.json', 'application/json', JSON.stringify(workspace, null, 2));
        break;
      case 'export-csv':
        download('reifold-tasks.csv', 'text/csv;charset=utf-8', exportCSV(workspace));
        break;
      case 'export-activity':
        download('reifold-activity.json', 'application/json', JSON.stringify({ project: workspace.project, history: workspace.history }, null, 2));
        break;
      case 'download-recovery':
        if (corruptSnapshot !== undefined) download('reifold-recovery.json', 'application/octet-stream', corruptSnapshot);
        break;
      case 'review-recovery':
        if (corruptSnapshot !== undefined) showControls('Replace unreadable workspace', `<div class="detail-body">
          <p>This overwrites the unreadable browser copy with the workspace currently shown. Download the original first to keep a copy.</p>
          <footer class="dialog-actions">${button('download-recovery', 'Download original', 'export', true)}
          ${button('replace-recovery', 'Replace browser copy', 'restore', true, 'primary')}</footer></div>`);
        break;
      case 'replace-recovery': {
        const original = corruptSnapshot;
        corruptSnapshot = undefined;
        if (await commit(workspace, 'Browser workspace replaced.')) controls.close();
        else corruptSnapshot = original;
        break;
      }
      case 'use-cloud':
        await useCloud();
        break;
      case 'use-local':
        if (cloudWorkspace) useLocal();
        break;
      case 'cloud-reload':
        if (!cloudWorkspace) break;
        await cloudOperation('Reloading cloud workspace…', async () => {
          const session = await cloud.getSession();
          if (!session || session.user.id !== cloudWorkspace.userId) {
            useLocal();
            throw new Error('The cloud session ended. Sign in again from Data settings.');
          }
          await loadCloud(session);
        });
        break;
      case 'cloud-sign-out':
        if (!cloudWorkspace) break;
        if (await cloudOperation('Signing out…', () => cloud.signOut())) useLocal();
        break;
    }
  }

  document.addEventListener('click', event => {
    const target = event.target.closest('button, a');
    if (!target) return;
    const { view, action, section, lane, insightWorkstream, insightStatus, task } = target.dataset;
    if (target instanceof HTMLAnchorElement && (event.metaKey || event.ctrlKey || event.shiftKey || event.altKey)) return;
    if (cloudBusy) { event.preventDefault(); return; }
    if (view) { event.preventDefault(); go(view); }
    else if (task) { event.preventDefault(); if (controls.open) controls.close(); openTask(task); }
    else if (action) actions(action, target);
    else if (section && (state.view === 'insights' || state.view === 'settings')) {
      state[state.view] = section;
      renderMain();
      main.querySelector(`[data-section="${CSS.escape(section)}"]`)?.focus();
    } else if (lane) {
      state.lane = lane;
      if (state.filter.status && state.filter.status !== lane) { state.filter.status = ''; renderToolbar(); }
      renderBoard(true);
      main.querySelector(`[data-lane="${lane}"]`)?.focus();
    } else if (insightWorkstream || insightStatus) {
      Object.assign(state.filter, { workstream: insightWorkstream || '', status: insightStatus || '', query: '', archived: false });
      state.showSearch = false;
      go('board');
    }
  });

  document.addEventListener('submit', async event => {
    const form = event.target;
    if (!form.dataset.form) return;
    event.preventDefault();
    if (cloudBusy) return;
    const values = Object.fromEntries(new FormData(form));
    switch (form.dataset.form) {
      case 'task': {
        const editing = form.dataset.edit === 'true';
        const id = editing ? details.dataset.taskId : values.id.trim();
        if (await change({ type: editing ? 'edit' : 'create', id, task: values }, editing ? 'Task updated.' : 'Task created.', { undo: true }) && details.open) openTask(id);
        break;
      }
      case 'filters':
        Object.assign(state.filter, { workstream: values.workstream, status: values.status, archived: Boolean(values.archived) });
        controls.close();
        filterChanged(true);
        break;
      case 'preferences':
        await change({ type: 'settings', preferences: values }, 'Appearance updated.');
        main.querySelector('[data-form="preferences"] button[type="submit"]')?.focus();
        break;
      case 'workspace':
        await change({ type: 'settings', project: values.project, preferences: { layout: values.layout } }, 'Workspace updated.');
        main.querySelector('[data-form="workspace"] button[type="submit"]')?.focus();
        break;
      case 'rename-workstream':
        if (await change({ type: 'rename-workstream', from: values.from, to: values.to }, 'Workstream renamed.', { undo: true })) {
          if (state.filter.workstream === values.from) state.filter.workstream = values.to.trim();
          main.querySelector('[data-form="rename-workstream"] button[type="submit"]')?.focus();
        }
        break;
      case 'cloud-sign-in':
        await useCloud(values);
        break;
    }
  });

  document.addEventListener('input', event => {
    if (event.target.id !== 'task-search') return;
    state.filter.query = event.target.value;
    clearTimeout(searchTimer);
    searchTimer = setTimeout(() => {
      if (state.view !== 'board') return;
      const count = renderBoard(true);
      $('announcements').textContent = `${count} matching ${count === 1 ? 'task' : 'tasks'}.`;
    }, 130);
  });
  $('import-file').addEventListener('change', event => {
    const file = event.target.files[0];
    event.target.value = '';
    if (file) void readImport(file, state.importMode);
  });
  details.addEventListener('change', event => {
    if (event.target.id === 'move-task') moveTask(details.dataset.taskId, event.target.value);
  });

  function clearDropMarkers() {
    for (const node of main.querySelectorAll('[data-drop-active]')) delete node.dataset.dropActive;
  }
  main.addEventListener('dragstart', event => {
    const card = event.target.closest('[data-card][draggable="true"]');
    if (!card) return;
    dragged = card.dataset.card;
    event.dataTransfer.setData('text/plain', dragged);
    event.dataTransfer.effectAllowed = 'move';
  });
  main.addEventListener('dragover', event => {
    const zone = event.target.closest('[data-dropzone]');
    if (!dragged || !zone) return;
    event.preventDefault();
    event.dataTransfer.dropEffect = 'move';
    if (!zone.dataset.dropActive) { clearDropMarkers(); zone.dataset.dropActive = 'true'; }
  });
  main.addEventListener('drop', event => {
    const zone = event.target.closest('[data-dropzone]');
    if (!dragged || !zone) return;
    event.preventDefault();
    const before = event.target.closest('[data-card]')?.dataset.card;
    if (before !== dragged) moveTask(dragged, zone.dataset.dropzone, before);
    dragged = undefined;
    clearDropMarkers();
  });
  main.addEventListener('dragend', () => { dragged = undefined; clearDropMarkers(); });
  window.addEventListener('hashchange', route);
  document.addEventListener('keydown', event => {
    const tab = event.target.closest('[role="tab"][data-section]');
    if (tab && ['ArrowLeft', 'ArrowRight', 'Home', 'End'].includes(event.key)) {
      const tabs = [...tab.closest('[role="tablist"]').querySelectorAll('[role="tab"]')];
      const index = tabs.indexOf(tab);
      const nextIndex = {
        ArrowLeft: (index - 1 + tabs.length) % tabs.length,
        ArrowRight: (index + 1) % tabs.length,
        Home: 0, End: tabs.length - 1,
      }[event.key];
      event.preventDefault();
      tabs[nextIndex].click();
      return;
    }
    if (event.key !== '/' || event.altKey || event.ctrlKey || event.metaKey || event.shiftKey
        || state.view !== 'board' || details.open || controls.open
        || event.target.closest('input, textarea, select, [contenteditable]')) return;
    event.preventDefault();
    actions('search');
  });

  renderAll();
  if (cloudEnabled) {
    let cloudUser;
    try { cloudUser = sessionStorage.getItem(cloudModeKey); } catch {}
    if (cloudUser) {
      const restored = await cloudOperation('Opening cloud workspace…', async () => {
        cloud = await window.ReifoldCloud.create(cloudConfig);
        const session = await cloud.getSession();
        if (session?.user.id !== cloudUser) throw new Error('Your cloud session ended. The local workspace is active.');
        await loadCloud(session);
      });
      if (!restored) rememberCloud();
    }
  }
  route();
})();
