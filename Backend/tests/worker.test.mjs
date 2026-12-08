import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { stripTypeScriptTypes } from 'node:module'
import { webcrypto } from 'node:crypto'
import vm from 'node:vm'

function handler(secret, action = async () => ({ processed: 1 })) {
  let source = readFileSync(new URL('../supabase/functions/_shared/worker.ts', import.meta.url), 'utf8')
  source = stripTypeScriptTypes(source, { mode: 'transform' }).replace(/^export /gm, '')
  const context = vm.createContext({ Request, Response, TextEncoder, crypto: webcrypto,
    Deno: { env: { get: () => secret } } })
  vm.runInContext(source + '\nglobalThis.wrap=workerEndpoint;', context)
  return context.wrap(action)
}
const req = (value, method = 'POST') => new Request('https://test.invalid/dispatcher', {
  method, headers: value ? { Authorization: value } : {},
})
test('unconfigured dispatcher does not process work', async () => {
  assert.equal((await handler(undefined)(req('Bearer token'))).status, 503)
})
test('missing bearer and a user JWT cannot authorize the worker', async () => {
  for (const token of [undefined, 'Bearer wrong', 'Bearer eyJ-user-session-token', 'Basic secret']) {
    assert.equal((await handler('server-only-secret')(req(token))).status, 401)
  }
})
test('configured server secret authorizes processing', async () => {
  const response = await handler('server-only-secret')(req('Bearer server-only-secret'))
  assert.equal(response.status, 200)
  assert.deepEqual(await response.json(), { processed: 1 })
})
test('private worker rejects unexpected methods', async () => {
  assert.equal((await handler('secret')(req('Bearer secret', 'GET'))).status, 405)
})
test('private worker errors do not leak credentials', async () => {
  const response = await handler('secret', async () => { throw new Error('private key and token') })(req('Bearer secret'))
  assert.equal(response.status, 500)
  assert.doesNotMatch(await response.text(), /private|token|secret/)
})
