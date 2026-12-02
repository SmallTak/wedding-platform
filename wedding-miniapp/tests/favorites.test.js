import test from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import { reactive, watch } from 'vue'

const source = await readFile(new URL('../src/lib/favorites.js', import.meta.url), 'utf8')
async function fixture() {
  const calls = [], session = reactive({ token: 'account-a', generation: 0 })
  const request = (...args) => new Promise((resolve, reject) => calls.push({ args, resolve, reject }))
  // Run the actual store with controlled request completion order and Vue's synchronous watcher.
  const body = source.replace(/^import .*$/gm, '').replace(/export /g, '')
  const store = new Function('reactive', 'watch', 'session', 'request', 'ensureLogin', 'notify', body + '\nreturn { favorites, refreshFavorites, setFavorite, isFavorite }')
    (reactive, watch, session, request, async () => {}, () => {})
  return { ...store, session, calls }
}
const tick = async () => { for (let n = 0; n < 8; n++) await Promise.resolve() }

test('account switch discards late favorite reads and late mutations', async () => {
  const f = await fixture()
  const read = f.refreshFavorites(); f.session.token = 'account-b'; f.session.generation++
  f.calls[0].resolve([42]); await read
  assert.deepEqual([...f.favorites.ids], [])
  f.favorites.loaded = true
  const write = f.setFavorite(7, true); await tick()
  f.session.token = 'account-c'; f.session.generation++; f.calls[1].resolve({ favorited: true }); await write
  assert.deepEqual([...f.favorites.ids], []); assert.equal(f.favorites.loaded, false)
})

test('a read started during a mutation cannot overwrite its completed result', async () => {
  const f = await fixture(); f.favorites.loaded = true
  const write = f.setFavorite(7, true); await tick()
  const read = f.refreshFavorites()
  f.calls[0].resolve({ favorited: true }); await write
  f.calls[1].resolve([]); await read
  assert.equal(f.isFavorite(7), true)
})

test('duplicate taps issue one write and failure keeps the saved state', async () => {
  const f = await fixture(); f.favorites.loaded = true; f.favorites.ids = [7]
  const first = f.setFavorite(7, false); const second = f.setFavorite(7, false); await tick()
  assert.equal(f.calls.length, 1)
  f.calls[0].reject(new Error('offline')); await Promise.all([first, second])
  assert.equal(f.isFavorite(7), true); assert.equal(f.favorites.pending[7], undefined)
})

test('renewing credentials for the same account preserves the favorites and pending response', async () => {
  const f = await fixture(); f.favorites.ids = [7]; f.favorites.loaded = true
  const read = f.refreshFavorites(); f.session.token = 'renewed-account-a'
  assert.equal(f.isFavorite(7), true)
  f.calls[0].resolve([7, 8]); await read
  assert.deepEqual([...f.favorites.ids], [7, 8]); assert.equal(f.favorites.loaded, true)
})
