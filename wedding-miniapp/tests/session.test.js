import test from 'node:test'
import assert from 'node:assert/strict'
import { createSessionClient } from '../src/lib/session-client.js'

const now = Date.parse('2026-10-10T10:00:00Z')
const expiry = offset => new Date(now + offset).toISOString()
const success = data => ({ statusCode: 200, data })
const unauthorized = { statusCode: 401, data: { message: '未认证' } }
const tick = async () => { for (let n = 0; n < 10; n++) await Promise.resolve() }
const deferred = () => { let resolve, reject; const promise = new Promise((a, b) => { resolve = a; reject = b }); return { promise, resolve, reject } }
function fixture(options = {}) {
  const state = { token: 'old', user: { id: 7 }, expiresAt: expiry(3600000), generation: 0, notice: '', ...options.state }
  const calls = [], storage = new Map([['wedding_booking_submission', { requestId: 'same-order' }]])
  let logins = 0
  const client = createSessionClient({ state, now: () => now,
    storage: { setStorageSync: (k, v) => storage.set(k, v), removeStorageSync: k => storage.delete(k) },
    transport: async (...args) => { calls.push(args); return options.transport ? options.transport(...args) : success({ ok: true }) },
    authenticate: async () => { logins++; return options.authenticate ? options.authenticate() : { accessToken: 'new', user: { id: 7 }, expiresAt: expiry(28800000) } },
  })
  return { ...client, state, calls, storage, logins: () => logins }
}

test('valid tokens remain valid until the refresh margin; guests browsing do not log in', async () => {
  const f = fixture()
  await f.restore(); await f.request('/auth/me', 'GET', null, true)
  assert.equal(f.logins(), 0); assert.equal(f.calls[0][3], 'old')
  f.logout(); await f.restore(); await f.request('/public/home')
  await assert.rejects(f.request('/customer/favorites', 'GET', null, true), /请先登录/)
  assert.equal(f.logins(), 0); assert.equal(f.calls.at(-1)[3], '')
})

test('returning after expiry merges concurrent refreshes and preserves account/draft state', async () => {
  const gate = deferred(), f = fixture({ state: { expiresAt: expiry(-86400000) }, authenticate: () => gate.promise })
  const requests = [f.restore(), f.request('/auth/me', 'GET', null, true), f.request('/customer/favorites/ids', 'GET', null, true)]
  await tick(); assert.equal(f.logins(), 1); assert.equal(f.calls.length, 0)
  gate.resolve({ accessToken: 'new', user: { id: 7 }, expiresAt: expiry(28800000) })
  await Promise.all(requests)
  assert(f.calls.every(c => c[3] === 'new')); assert.equal(f.state.generation, 0)
  assert.equal(f.storage.get('wedding_mini_expires_at'), expiry(28800000))
  assert.equal(f.storage.get('wedding_booking_submission').requestId, 'same-order')
})

test('old installations without an expiry refresh before the first authenticated request', async () => {
  const f = fixture({ state: { expiresAt: '' } })
  await f.request('/auth/me', 'GET', null, true)
  assert.equal(f.logins(), 1); assert.equal(f.calls[0][3], 'new')
})

test('server-side expiry refreshes once for simultaneous reads and retries each read once', async () => {
  const gate = deferred(), f = fixture({ authenticate: () => gate.promise, transport: (p, m, d, token) => token === 'old' ? unauthorized : success(p) })
  const a = f.request('/a', 'GET', null, true), b = f.request('/b', 'GET', null, true)
  await tick(); assert.equal(f.logins(), 1)
  gate.resolve({ accessToken: 'new', user: { id: 7 }, expiresAt: expiry(28800000) })
  assert.deepEqual(await Promise.all([a, b]), ['/a', '/b'])
  assert.equal(f.calls.length, 4)
})

test('a second unauthorized read ends recovery with a friendly message, without a retry loop', async () => {
  const f = fixture({ transport: () => unauthorized })
  await assert.rejects(f.request('/auth/me', 'GET', null, true), error => error.code === 'SESSION_EXPIRED' && !error.message.includes('未认证'))
  assert.equal(f.logins(), 1); assert.equal(f.calls.length, 2); assert.equal(f.state.token, '')
  assert.match(f.state.notice, /重新登录/)
})

test('expired credentials are renewed before sending an order, but rejected mutations are never replayed', async () => {
  const f = fixture({ state: { expiresAt: expiry(-1) } })
  await f.request('/customer/reservations', 'POST', { requestId: 'same' }, true)
  assert.equal(f.logins(), 1); assert.equal(f.calls.length, 1); assert.equal(f.calls[0][3], 'new')
  for (const method of ['POST', 'PUT', 'DELETE']) {
    const failed = fixture({ transport: () => unauthorized })
    await assert.rejects(failed.request('/mutation', method, {}, true), /重新登录/)
    assert.equal(failed.calls.length, 1); assert.equal(failed.logins(), 0)
  }
})

test('network failures preserve the previous session for a later recovery', async () => {
  let offline = true
  const f = fixture({ state: { expiresAt: expiry(-1) }, authenticate: () => {
    if (offline) throw new Error('网络连接失败')
    return { accessToken: 'new', user: { id: 7 }, expiresAt: expiry(28800000) }
  } })
  await assert.rejects(f.restore(), /网络/)
  assert.equal(f.state.token, 'old'); assert.equal(f.state.generation, 0)
  offline = false; await f.restore(); assert.equal(f.state.token, 'new')
})

test('a revoked login clears credentials and never sends the pending business request', async () => {
  const f = fixture({ state: { expiresAt: expiry(-1) }, authenticate: () => { throw Object.assign(new Error('rejected'), { status: 403 }) } })
  await assert.rejects(f.request('/auth/me', 'GET', null, true), /重新登录/)
  assert.equal(f.state.token, ''); assert.equal(f.calls.length, 0)
})

test('logout during recovery cannot resurrect a session or interfere with a later login', async () => {
  const gate = deferred(); let attempt = 0
  const f = fixture({ state: { expiresAt: expiry(-1) }, authenticate: () => ++attempt === 1 ? gate.promise : { accessToken: 'another', user: { id: 8 }, expiresAt: expiry(28800000) } })
  const pending = f.restore(), rejected = assert.rejects(pending, /登录状态已变化/)
  await tick(); f.logout(); await f.login()
  gate.resolve({ accessToken: 'late', user: { id: 7 }, expiresAt: expiry(28800000) })
  await rejected
  assert.equal(f.state.token, 'another'); assert.equal(f.state.user.id, 8)
})

test('an identity change during automatic recovery cannot replay a request under a different account', async () => {
  const f = fixture({ state: { expiresAt: expiry(-1) }, authenticate: () => ({ accessToken: 'other', user: { id: 8 }, expiresAt: expiry(28800000) }) })
  await assert.rejects(f.request('/customer/reservations', 'POST', {}, true), /登录状态已变化/)
  assert.equal(f.state.token, ''); assert.equal(f.calls.length, 0)
})

test('late responses from a signed-out account cannot return private data or clear a new session', async () => {
  for (const response of [success({ private: true }), unauthorized]) {
    const gate = deferred(), f = fixture({ transport: () => gate.promise })
    const pending = f.request('/auth/me', 'GET', null, true), rejected = assert.rejects(pending, /登录状态已变化/)
    await tick(); f.logout(); await f.login(); gate.resolve(response); await rejected
    assert.equal(f.state.token, 'new'); assert.equal(f.calls.length, 1)
  }
})
