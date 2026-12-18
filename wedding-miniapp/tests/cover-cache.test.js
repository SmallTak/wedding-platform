import test from 'node:test'
import assert from 'node:assert/strict'
import { createCoverCache, coverStyle } from '../src/lib/cover-cache.js'

const a = { id: 1, collection: 10, src: 'https://example.com/1.jpg', x: 40, y: 60 }
const b = { ...a, id: 2, src: 'https://example.com/2.jpg' }

function mock() {
  const files = new Set()
  const fs = {
    accessSync(path) { if (!files.has(path)) throw Error('missing') },
    statSync: () => ({ size: 1024 }),
    copyFile({ destPath, success }) { files.add(destPath); success() },
    unlink({ filePath }) { files.delete(filePath) },
  }
  return {
    files, fs, env: { USER_DATA_PATH: 'wxfile://usr' },
    getFileSystemManager: () => fs,
    getStorageSync() { return structuredClone(this.data) },
    setStorageSync(key, data) { this.data = structuredClone(data) },
    getImageInfo({ success }) { success({ path: 'tmp', width: 800, height: 600 }) },
  }
}

test('cold launch, warm offline launch, reorder and focal changes reuse local files', async () => {
  const wx = mock()
  const cache = createCoverCache(wx)
  assert.deepEqual(cache.read(), [])
  cache.sync([a, b])
  await cache.save(b)
  await cache.save(a)
  const warm = createCoverCache(wx)
  const slides = warm.read()
  assert.deepEqual(slides.map(s => s.id), [1, 2])
  assert.ok(slides.every(s => wx.files.has(s.local)))
  warm.sync([b, { ...a, x: 75 }])
  const updated = createCoverCache(wx).read()
  assert.deepEqual(updated, [slides[1], { ...slides[0], x: 75 }])
})

test('replacement and unlisting remove files, even during a pending copy', async () => {
  const wx = mock()
  const cache = createCoverCache(wx)
  cache.sync([a])
  await cache.save(a)
  cache.sync([{ ...a, src: b.src }])
  assert.equal(wx.files.size, 0)
  const saving = cache.save({ ...a, src: b.src })
  await Promise.resolve()
  assert.equal(wx.files.size, 1)
  cache.sync([])
  await saving
  assert.equal(wx.files.size, 0)
  assert.deepEqual(createCoverCache(wx).read(), [])
})

test('invalid local image can be cached again, missing and expired images are skipped', async () => {
  const wx = mock()
  const cache = createCoverCache(wx)
  cache.sync([a, b])
  await cache.save(a)
  cache.invalidate(wx.data[0].local)
  assert.equal(wx.files.size, 0)
  await cache.save(a)
  await cache.save(b)
  wx.files.delete(wx.data[0].local)
  wx.data[1].savedAt -= 86400001
  assert.deepEqual(createCoverCache(wx).read(), [])
  assert.equal(wx.files.size, 0)
})

test('storage limits and private query parameters do not block remote slides', async () => {
  const wx = mock()
  const cache = createCoverCache(wx)
  const signed = { ...b, src: b.src + '?secret=token' }
  assert.deepEqual(cache.sync([a, signed]), [a, signed])
  wx.fs.statSync = () => ({ size: 5000000 })
  await cache.save(a)
  await cache.save(signed)
  assert.deepEqual(wx.data, [])
  wx.fs.copyFile = ({ fail }) => fail()
  wx.fs.statSync = () => ({ size: 1024 })
  await cache.save(a)
  assert.deepEqual(cache.sync([a]), [a])
})

test('cached crop matches cover positioning for wide and tall photos', () => {
  const phone = { windowWidth: 400, windowHeight: 800 }
  assert.deepEqual(coverStyle({ ...a, width: 800, height: 800 }, phone),
    { width: '200%', height: '100%', left: '-40%', top: '0%' })
  assert.deepEqual(coverStyle({ ...a, width: 200, height: 800 }, phone),
    { width: '100%', height: '200%', left: '0%', top: '-60%' })
})
