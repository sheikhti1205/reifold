const test = require('node:test');
const assert = require('node:assert/strict');
const cloud = require('../cloud.js');

function fakeClient(overrides = {}) {
  const calls = [];
  const results = {
    signIn: { data: { session: { user: { id: 'user-1' } } }, error: null },
    session: { data: { session: null }, error: null },
    signOut: { error: null },
    load: { data: null, error: null },
    insert: { error: null },
    update: { data: [], error: null },
    ...overrides,
  };

  const client = {
    auth: {
      async signInWithPassword(credentials) {
        calls.push(['signIn', credentials]);
        return results.signIn;
      },
      async getSession() {
        calls.push(['getSession']);
        return results.session;
      },
      async signOut() {
        calls.push(['signOut']);
        return results.signOut;
      },
    },
    from(table) {
      calls.push(['from', table]);
      let mode = 'load';
      const loadChain = {
        eq(column, value) {
          calls.push(['eq', column, value]);
          return {
            async maybeSingle() {
              calls.push(['maybeSingle']);
              return results.load;
            },
          };
        },
      };
      const builder = {
        select(columns) {
          calls.push(['select', columns]);
          if (mode === 'update') return Promise.resolve(results.update);
          return loadChain;
        },
        insert(values) {
          calls.push(['insert', values]);
          return Promise.resolve(results.insert);
        },
        update(values) {
          mode = 'update';
          calls.push(['update', values]);
          return builder;
        },
        eq(column, value) {
          calls.push(['eq', column, value]);
          return builder;
        },
      };
      return builder;
    },
  };
  return { client, calls, results };
}

async function adapterFor(overrides = {}, options = {}) {
  const fake = fakeClient(overrides);
  const adapter = await cloud.create({
    url: 'https://project.supabase.co',
    publishableKey: 'sb_publishable_test',
    createClient: (url, key) => {
      fake.calls.push(['createClient', url, key]);
      return fake.client;
    },
    randomUUID: () => 'new-version',
    ...options,
  });
  return { adapter, fake };
}

test('pins the exact published Supabase v2 browser build', () => {
  assert.equal(cloud.SUPABASE_VERSION, '2.119.2');
  assert.equal(cloud.SUPABASE_CDN_URL,
    'https://cdn.jsdelivr.net/npm/@supabase/supabase-js@2.119.2/dist/umd/supabase.js');
  assert.equal(cloud.TABLE, 'reifold_workspaces');
});

test('requires runtime configuration and calls createClient with it', async () => {
  await assert.rejects(cloud.create({}), error =>
    error instanceof cloud.CloudError && error.code === 'config');

  const fake = fakeClient();
  const adapter = await cloud.create({
    url: 'https://project.supabase.co',
    publishableKey: 'sb_publishable_test',
    createClient: (url, key) => {
      fake.calls.push(['createClient', url, key]);
      return fake.client;
    },
  });
  assert.deepEqual(fake.calls[0], ['createClient', 'https://project.supabase.co', 'sb_publishable_test']);
  for (const name of ['signIn', 'getSession', 'signOut', 'load', 'save']) {
    assert.equal(typeof adapter[name], 'function');
  }
});

test('injects the pinned CDN script and waits for the browser global', async () => {
  const listeners = {};
  const script = {
    dataset: {},
    addEventListener(type, listener) { listeners[type] = listener; },
  };
  const document = {
    head: { append(node) { document.appended = node; } },
    createElement(tag) {
      assert.equal(tag, 'script');
      return script;
    },
  };
  const scope = {};
  const fake = fakeClient();
  const creating = cloud.create({
    url: 'https://project.supabase.co',
    publishableKey: 'sb_publishable_test',
    document,
    globalScope: scope,
    randomUUID: () => 'new-version',
  });

  assert.equal(document.appended, script);
  assert.equal(script.src, cloud.SUPABASE_CDN_URL);
  assert.equal(script.dataset.reifoldSupabase, cloud.SUPABASE_VERSION);

  scope.supabase = {
    createClient: (url, key) => {
      fake.calls.push(['createClient', url, key]);
      return fake.client;
    },
  };
  listeners.load();

  const adapter = await creating;
  assert.equal(typeof adapter.save, 'function');
  assert.deepEqual(fake.calls[0], ['createClient', 'https://project.supabase.co', 'sb_publishable_test']);
});

test('uses an injected client without loading the CDN build', async () => {
  let loads = 0;
  const fake = fakeClient();
  const adapter = await cloud.create({
    url: 'https://project.supabase.co',
    publishableKey: 'sb_publishable_test',
    createClient: () => fake.client,
    loadSdk: () => {
      loads += 1;
      return Promise.reject(new Error('the CDN loader must not run'));
    },
  });
  assert.equal(loads, 0);
  assert.equal(typeof adapter.load, 'function');
});

test('rejects an SDK or client without the required surface', async () => {
  await assert.rejects(cloud.create({
    url: 'https://project.supabase.co',
    publishableKey: 'sb_publishable_test',
    loadSdk: async () => ({}),
  }), error => error instanceof cloud.CloudError && error.code === 'sdk');

  await assert.rejects(cloud.create({
    url: 'https://project.supabase.co',
    publishableKey: 'sb_publishable_test',
    createClient: () => ({}),
  }), error => error instanceof cloud.CloudError && error.code === 'client');
});

test('signs in with email and password and returns the session', async () => {
  const { adapter, fake } = await adapterFor({
    signIn: { data: { session: { user: { id: 'user-1' }, access_token: 'token' } }, error: null },
  });
  const session = await adapter.signIn('person@example.com', 'secret');
  assert.equal(session.user.id, 'user-1');
  assert.deepEqual(fake.calls.find(call => call[0] === 'signIn')[1],
    { email: 'person@example.com', password: 'secret' });
});

test('surfaces sign-in failures and a missing session as cloud errors', async () => {
  const { adapter } = await adapterFor({
    signIn: { data: { session: null }, error: { message: 'Invalid login credentials', code: 'invalid_credentials' } },
  });
  await assert.rejects(adapter.signIn('person@example.com', 'wrong'), error =>
    error instanceof cloud.CloudError
    && error.code === 'invalid_credentials'
    && /Invalid login credentials/.test(error.message));

  const { adapter: noSession } = await adapterFor({ signIn: { data: { session: null }, error: null } });
  await assert.rejects(noSession.signIn('person@example.com', 'secret'), error =>
    error instanceof cloud.CloudError && error.code === 'auth');
});

test('reads the current session and returns null when signed out', async () => {
  const session = { user: { id: 'user-1' } };
  const { adapter, fake } = await adapterFor({ session: { data: { session }, error: null } });
  assert.equal(await adapter.getSession(), session);
  assert.deepEqual(fake.calls.at(-1), ['getSession']);

  const { adapter: empty } = await adapterFor({ session: { data: { session: null }, error: null } });
  assert.equal(await empty.getSession(), null);

  const { adapter: broken } = await adapterFor({
    session: { data: null, error: { message: 'session store unavailable', code: 'auth' } },
  });
  await assert.rejects(broken.getSession(), error =>
    error instanceof cloud.CloudError && error.code === 'auth');
});

test('signs out and surfaces sign-out errors', async () => {
  const { adapter, fake } = await adapterFor();
  await adapter.signOut();
  assert.deepEqual(fake.calls.at(-1), ['signOut']);

  const { adapter: broken } = await adapterFor({ signOut: { error: { message: 'network down', code: 'auth' } } });
  await assert.rejects(broken.signOut(), error =>
    error instanceof cloud.CloudError && /network down/.test(error.message));
});

test('loads a workspace row, returns null for no row, and throws query errors', async () => {
  const row = { workspace: { schema_version: 1, project: 'Cloud' }, version: 'version-1' };
  const { adapter, fake } = await adapterFor({ load: { data: row, error: null } });
  assert.deepEqual(await adapter.load('user-1'), row);
  assert.deepEqual(fake.calls.filter(call => call[0] === 'eq'), [['eq', 'owner_id', 'user-1']]);
  assert.equal(fake.calls.some(call => call[0] === 'select' && call[1] === 'workspace,version'), true);

  const { adapter: empty } = await adapterFor({ load: { data: null, error: null } });
  assert.equal(await empty.load('user-1'), null);

  const { adapter: broken } = await adapterFor({
    load: { data: null, error: { message: 'permission denied', code: '42501' } },
  });
  await assert.rejects(broken.load('user-1'), error =>
    error instanceof cloud.CloudError
    && error.code === '42501'
    && /permission denied/.test(error.message));

  await assert.rejects(adapter.load(''), error =>
    error instanceof cloud.CloudError && error.code === 'user');
});

test('inserts a new row only with a null prior version', async () => {
  const { adapter, fake } = await adapterFor({ insert: { error: null } });
  const workspace = { schema_version: 1, project: 'New' };
  assert.equal(await adapter.save('user-1', workspace, null), 'new-version');
  assert.deepEqual(fake.calls.find(call => call[0] === 'insert')[1],
    { owner_id: 'user-1', workspace, version: 'new-version' });
  assert.equal(fake.calls.some(call => call[0] === 'update'), false);
});

test('distinguishes an existing row from an update conflict and never updates on insert', async () => {
  const { adapter, fake } = await adapterFor({
    insert: { error: { code: '23505', message: 'duplicate key value violates unique constraint' } },
  });
  await assert.rejects(adapter.save('user-1', {}, null), error =>
    error instanceof cloud.CloudDuplicateError
    && error.code === 'duplicate'
    && !(error instanceof cloud.CloudConflictError));
  assert.equal(fake.calls.some(call => call[0] === 'update'), false);
});

test('throws on a non-duplicate insert error without updating', async () => {
  const { adapter, fake } = await adapterFor({
    insert: { error: { message: 'permission denied', code: '42501' } },
  });
  await assert.rejects(adapter.save('user-1', {}, null), error =>
    error instanceof cloud.CloudError
    && error.code === '42501'
    && !(error instanceof cloud.CloudDuplicateError));
  assert.equal(fake.calls.some(call => call[0] === 'update'), false);
});

test('updates by owner and prior version and returns the new version', async () => {
  const { adapter, fake } = await adapterFor({
    update: { data: [{ version: 'new-version' }], error: null },
  });
  const workspace = { schema_version: 1, project: 'Changed' };
  assert.equal(await adapter.save('user-1', workspace, 'version-1'), 'new-version');
  assert.deepEqual(fake.calls.filter(call => call[0] === 'eq'),
    [['eq', 'owner_id', 'user-1'], ['eq', 'version', 'version-1']]);
  assert.deepEqual(fake.calls.find(call => call[0] === 'update')[1], { workspace, version: 'new-version' });
  assert.equal(fake.calls.some(call => call[0] === 'insert'), false);
});

test('treats an update that matches no row as a conflict', async () => {
  const { adapter, fake } = await adapterFor({ update: { data: [], error: null } });
  await assert.rejects(adapter.save('user-1', {}, 'stale-version'), error =>
    error instanceof cloud.CloudConflictError
    && error.code === 'conflict'
    && !(error instanceof cloud.CloudDuplicateError));
  assert.equal(fake.calls.some(call => call[0] === 'insert'), false);
});

test('throws on an update error without inserting or writing twice', async () => {
  const { adapter, fake } = await adapterFor({
    update: { data: null, error: { message: 'network down', code: 'FETCH_ERROR' } },
  });
  await assert.rejects(adapter.save('user-1', {}, 'version-1'), error =>
    error instanceof cloud.CloudError && error.code === 'FETCH_ERROR');
  assert.equal(fake.calls.filter(call => call[0] === 'update').length, 1);
  assert.equal(fake.calls.some(call => call[0] === 'insert'), false);
});

test('refuses an update without an explicit prior version', async () => {
  const { adapter, fake } = await adapterFor();
  await assert.rejects(adapter.save('user-1', {}, undefined), error =>
    error instanceof cloud.CloudError && error.code === 'version');
  assert.equal(fake.calls.some(call => call[0] === 'from'), false);
});

test('generates a UUID version when no generator is injected', async () => {
  const fake = fakeClient({ insert: { error: null } });
  const adapter = await cloud.create({
    url: 'https://project.supabase.co',
    publishableKey: 'sb_publishable_test',
    createClient: () => fake.client,
  });
  const version = await adapter.save('user-1', {}, null);
  assert.match(version, /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i);
});
