// HTTP boundary tests with a controlled Supabase client; SQL is tested separately.
// Node 24+ strips TS syntax. This does not replace deno check or hosted tests.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync, readdirSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import { resolve, dirname } from 'node:path'
import { stripTypeScriptTypes } from 'node:module'
import vm from 'node:vm'

const root = resolve(dirname(fileURLToPath(import.meta.url)), '../supabase/functions')
function harness({ validUser = true, profile = { user_type: 1, status: 1, is_full_profile: true } } = {}) {
  let forwardedToken
  const client = {
    auth: { getUser: async token => {
      forwardedToken = token
      return { data: { user: validUser ? { id: 'verified-user' } : null }, error: validUser ? null : {} }
    } },
    from: () => ({ select: () => ({ eq: () => ({ maybeSingle: async () => ({ data: profile, error: null }) }) }) }),
  }
  const ctx = vm.createContext({ Request, Response, BigInt,
    Deno: { env: { get: key => key === 'SUPABASE_URL' ? 'https://test.invalid' : 'test-public-key' } },
    createClient: () => client })
  let code = readFileSync(resolve(root, '_shared/http.ts'), 'utf8').replace(/^import .*\n/m, '')
  code = stripTypeScriptTypes(code, { mode: 'transform' }).replace(/^export /gm, '')
  vm.runInContext(code + '\nglobalThis.api={endpoint,postId,uuid,checked};', ctx)
  return { api: ctx.api, token: () => forwardedToken }
}
const request = (token, method = 'POST') => new Request('https://test.invalid/function', {
  method, headers: token ? { Authorization: token } : {},
})
test('all endpoint sources parse as TypeScript and register through shared auth', () => {
  for (const name of readdirSync(root)) {
    if (name.startsWith('_') || name === 'deno.json') continue
    const source = readFileSync(resolve(root, name, 'index.ts'), 'utf8')
    const js = stripTypeScriptTypes(source, { mode: 'transform' }).replace(/^import .*\n/gm, '')
    assert.match(js, name === 'service-fcm-dispatcher' ? /Deno\.serve\(workerEndpoint\(/ : /Deno\.serve\(endpoint\(/, name)
    new vm.Script(js)
  }
})
test('missing and malformed authorization are rejected before handler', async () => {
  const { api } = harness()
  for (const token of [undefined, 'anon-key', 'Bearer', 'Bearer a b']) {
    const response = await api.endpoint(() => { throw new Error('must not run') })(request(token))
    assert.equal(response.status, 401)
    assert.equal((await response.json()).code, 'UNAUTHENTICATED')
  }
})
test('identity is validated with Auth; invalid JWT never reaches handler', async () => {
  const { api } = harness({ validUser: false })
  assert.equal((await api.endpoint(() => ({}))(request('Bearer bad-jwt'))).status, 401)
})
test('missing, disabled and unknown-role profiles are denied', async () => {
  for (const profile of [null, { user_type: 1, status: 0, is_full_profile: true },
    { user_type: 99, status: 1, is_full_profile: true }]) {
    const { api } = harness({ profile })
    assert.equal((await api.endpoint(() => ({}))(request('Bearer valid-jwt'))).status, 403)
  }
})
test('verified server identity is passed to handler and token to Auth', async () => {
  const { api, token } = harness()
  const response = await api.endpoint(async (_req, identity) => ({ id: identity.user.id }))(request('Bearer jwt'))
  assert.equal(token(), 'jwt')
  assert.deepEqual(await response.json(), { id: 'verified-user' })
})
test('device deregistration can authenticate a disabled account without granting a role', async () => {
  const { api } = harness({ profile: null })
  const response = await api.endpoint(async (_req, identity) => ({ id: identity.user.id }), false)(request('Bearer jwt'))
  assert.equal(response.status, 200)
  assert.deepEqual(await response.json(), { id: 'verified-user' })
})
test('preflight needs no session; unsupported methods are explicit', async () => {
  const { api } = harness()
  const handler = api.endpoint(() => ({}))
  assert.equal((await handler(request(undefined, 'OPTIONS'))).status, 204)
  assert.equal((await handler(request(undefined, 'GET'))).status, 405)
})
test('internal errors do not expose private content or tokens', async () => {
  const { api } = harness()
  const response = await api.endpoint(() => { throw new Error('secret private content') })(request('Bearer jwt'))
  assert.equal(response.status, 500)
  assert.doesNotMatch(await response.text(), /secret|jwt/)
})
test('IDs reject unsafe formats and accept decimal PostgreSQL bigint as text', () => {
  const { api } = harness()
  assert.equal(api.postId('9223372036854775807'), '9223372036854775807')
  for (const value of [-1, 0, '1.5', '1e3', '9223372036854775808', null]) {
    assert.throws(() => api.postId(value))
  }
})
