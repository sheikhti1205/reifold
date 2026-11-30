/* ReiFold cloud workspace adapter.
 * Classic browser script: exposes window.ReifoldCloud.
 * Loads the pinned Supabase browser build only when create() is called.
 */
((root, factory) => {
  const api = factory(root);
  if (typeof module === 'object' && module.exports) module.exports = api;
  else root.ReifoldCloud = api;
})(globalThis, root => {
  'use strict';

  const SUPABASE_VERSION = '2.119.2';
  const SUPABASE_CDN_URL = `https://cdn.jsdelivr.net/npm/@supabase/supabase-js@${SUPABASE_VERSION}/dist/umd/supabase.js`;
  const SUPABASE_INTEGRITY = 'sha384-A97u3Qnt9GZHURO9YJZRe7VQgGUeFzcv6I1oIGnUTxQrCxnpQMwR0/G8F2zt9abZ';
  const TABLE = 'reifold_workspaces';
  const UNIQUE_VIOLATION = '23505';

  class CloudError extends Error {
    constructor(message, options = {}) {
      super(message);
      this.name = 'CloudError';
      this.code = options.code || 'cloud';
      if ('cause' in options) this.cause = options.cause;
    }
  }

  class CloudConflictError extends CloudError {
    constructor(message = 'This workspace changed in another session. Reload it before saving again.') {
      super(message, { code: 'conflict' });
      this.name = 'CloudConflictError';
    }
  }

  class CloudDuplicateError extends CloudError {
    constructor(message = 'A cloud workspace already exists for this account. Reload it before saving again.') {
      super(message, { code: 'duplicate' });
      this.name = 'CloudDuplicateError';
    }
  }

  const sdkPromises = new WeakMap();
  const loadedScopes = new WeakSet();

  function loadSdk(options = {}) {
    const scope = options.globalScope || root;
    const document = options.document || root.document;
    if (loadedScopes.has(scope) && scope.supabase?.createClient) return Promise.resolve(scope.supabase);
    if (sdkPromises.has(scope)) return sdkPromises.get(scope);
    const promise = new Promise((resolve, reject) => {
      if (!document || typeof document.createElement !== 'function' || !document.head) {
        reject(new CloudError('The Supabase browser SDK must be loaded in a browser.', { code: 'sdk' }));
        return;
      }
      const script = document.createElement('script');
      const fail = () => reject(new CloudError(`The Supabase ${SUPABASE_VERSION} browser SDK could not be loaded.`, { code: 'sdk' }));
      script.src = SUPABASE_CDN_URL;
      script.integrity = SUPABASE_INTEGRITY;
      script.async = true;
      script.crossOrigin = 'anonymous';
      if (script.dataset) script.dataset.reifoldSupabase = SUPABASE_VERSION;
      script.addEventListener('load', () => {
        if (!scope.supabase || typeof scope.supabase.createClient !== 'function') {
          fail();
          return;
        }
        loadedScopes.add(scope);
        resolve(scope.supabase);
      }, { once: true });
      script.addEventListener('error', fail, { once: true });
      document.head.append(script);
    });
    sdkPromises.set(scope, promise);
    promise.catch(() => sdkPromises.delete(scope));
    return promise;
  }

  const text = value => typeof value === 'string' ? value.trim() : '';

  function fail(label, error, fallbackCode) {
    const detail = error && error.message ? error.message : String(error || 'Unknown error');
    return new CloudError(`${label}: ${detail}`, {
      code: (error && error.code) || fallbackCode,
      cause: error,
    });
  }

  function assertUserId(userId) {
    if (typeof userId !== 'string' || !userId.trim()) {
      throw new CloudError('A signed-in user id is required.', { code: 'user' });
    }
  }

  /*
   * create({ url, publishableKey, createClient?, loadSdk?, randomUUID?,
   *          document?, globalScope? })
   * Injection points exist so the adapter can be tested without a browser or network.
   */
  async function create(options = {}) {
    const url = text(options.url);
    const publishableKey = text(options.publishableKey);
    if (!url || !publishableKey) {
      throw new CloudError('A Supabase project URL and publishable key are required.', { code: 'config' });
    }

    let createClient = options.createClient;
    if (typeof createClient !== 'function') {
      const sdk = typeof options.loadSdk === 'function' ? await options.loadSdk(options) : await loadSdk(options);
      createClient = sdk && sdk.createClient;
    }
    if (typeof createClient !== 'function') {
      throw new CloudError('The Supabase browser SDK did not provide createClient.', { code: 'sdk' });
    }

    let client;
    try {
      client = createClient(url, publishableKey);
    } catch (error) {
      throw fail('The Supabase client could not be created', error, 'client');
    }
    if (!client || !client.auth || typeof client.from !== 'function') {
      throw new CloudError('The Supabase client could not be created.', { code: 'client' });
    }

    const randomUUID = typeof options.randomUUID === 'function'
      ? options.randomUUID
      : () => {
        if (!root.crypto || typeof root.crypto.randomUUID !== 'function') {
          throw new CloudError('Secure random IDs are unavailable in this browser.', { code: 'uuid' });
        }
        return root.crypto.randomUUID();
      };

    function nextVersion() {
      const version = randomUUID();
      if (typeof version !== 'string' || !version) {
        throw new CloudError('A version id could not be generated.', { code: 'uuid' });
      }
      return version;
    }

    async function signIn(email, password) {
      let result;
      try {
        result = await client.auth.signInWithPassword({ email, password });
      } catch (error) {
        throw fail('Sign-in failed', error, 'auth');
      }
      if (result?.error) throw fail('Sign-in failed', result.error, 'auth');
      if (!result?.data?.session) throw new CloudError('Sign-in did not return a session.', { code: 'auth' });
      return result.data.session;
    }

    async function getSession() {
      let result;
      try {
        result = await client.auth.getSession();
      } catch (error) {
        throw fail('Could not read the session', error, 'auth');
      }
      if (result?.error) throw fail('Could not read the session', result.error, 'auth');
      return result?.data?.session ?? null;
    }

    async function signOut() {
      let result;
      try {
        result = await client.auth.signOut();
      } catch (error) {
        throw fail('Sign-out failed', error, 'auth');
      }
      if (result?.error) throw fail('Sign-out failed', result.error, 'auth');
    }

    async function load(userId) {
      assertUserId(userId);
      let result;
      try {
        result = await client.from(TABLE).select('workspace,version').eq('owner_id', userId).maybeSingle();
      } catch (error) {
        throw fail('Could not load the workspace', error, 'load');
      }
      if (result?.error) throw fail('Could not load the workspace', result.error, 'load');
      if (!result?.data) return null;
      return { workspace: result.data.workspace, version: result.data.version };
    }

    async function save(userId, workspace, previousVersion) {
      assertUserId(userId);
      if (previousVersion !== null && (typeof previousVersion !== 'string' || !previousVersion)) {
        throw new CloudError('A previous version is required to update a workspace.', { code: 'version' });
      }
      const version = nextVersion();

      if (previousVersion === null) {
        let result;
        try {
          result = await client.from(TABLE).insert({ owner_id: userId, workspace, version });
        } catch (error) {
          throw fail('Could not save the workspace', error, 'save');
        }
        if (result?.error) {
          if (result.error.code === UNIQUE_VIOLATION) throw new CloudDuplicateError();
          throw fail('Could not save the workspace', result.error, 'save');
        }
        return version;
      }

      let result;
      try {
        result = await client.from(TABLE)
          .update({ workspace, version })
          .eq('owner_id', userId)
          .eq('version', previousVersion)
          .select('version');
      } catch (error) {
        throw fail('Could not save the workspace', error, 'save');
      }
      if (result?.error) throw fail('Could not save the workspace', result.error, 'save');
      if (!Array.isArray(result?.data) || result.data.length === 0) throw new CloudConflictError();
      return version;
    }

    return { signIn, getSession, signOut, load, save };
  }

  return {
    SUPABASE_VERSION,
    SUPABASE_CDN_URL,
    TABLE,
    CloudError,
    CloudConflictError,
    CloudDuplicateError,
    create,
  };
});
