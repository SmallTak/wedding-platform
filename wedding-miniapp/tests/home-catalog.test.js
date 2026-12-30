import test from 'node:test'
import assert from 'node:assert/strict'
import { buildHomeCatalog, loadHomeCatalog } from '../src/lib/home-catalog.js'

const names = ['主题妆造', '美妆私教', '美甲美睫', '色彩分析', '风格诊断', '服装搭配', '摄影摄像', '女子瑜伽', '空间收纳', '女性成长主题沙龙', '婚礼定制']
const projects = names.map((name, index) => ({ name, id: 700 + index }))
const withoutSalon = projects.filter(item => item !== projects[9])

test('refresh keeps all Life links until the supplementary response supplies the new salon ID', async () => {
  const previous = buildHomeCatalog(projects)
  let resolve
  const pending = new Promise(done => { resolve = done })
  const updated = loadHomeCatalog(withoutSalon, () => pending, previous)
  const salon = { ...projects[9], id: 903 }
  resolve([salon])
  const next = await updated
  assert.deepEqual(previous.sections[2].links, projects.slice(7))
  assert.deepEqual(next.sections[2].links, [projects[7], projects[8], salon, projects[10]])
  assert.equal(next.sections[2].photos[0].id, salon.id)
})

test('failed category refresh keeps the previous catalog, confirmed withdrawal removes the salon', async () => {
  const previous = buildHomeCatalog(projects)
  const offline = async () => { throw new Error('offline') }
  assert.equal(await loadHomeCatalog(withoutSalon, offline, previous), previous)
  const partial = buildHomeCatalog(withoutSalon)
  assert.deepEqual(await loadHomeCatalog(withoutSalon, offline), partial)
  assert.deepEqual(await loadHomeCatalog(withoutSalon, async () => [], previous), partial)
})

test('a complete homepage skips the supplementary request', async () => {
  let calls = 0
  const catalog = await loadHomeCatalog(projects, async () => { calls++; return [] })
  assert.equal(calls, 0)
  assert.deepEqual(catalog, buildHomeCatalog(projects))
})

test('all 11 service links and four photos follow current IDs even when the feed is reordered', () => {
  const { sections, additional } = buildHomeCatalog([...projects].reverse())
  assert.deepEqual(sections.map(group => group.title), ['Beauty', 'Style', 'Life'])
  assert.deepEqual(sections.flatMap(group => group.links), projects)
  assert.deepEqual(sections.flatMap(group => group.photos.map(p => [p.asset, p.id])),
    [['makeup', 700], ['swatches', 703], ['gown', 705], ['gathering', 709]])
  assert.deepEqual(additional, [])
})

test('legacy labels keep IDs, supplementary salon is unique and new projects stay visible', () => {
  const salon = projects[9]
  const extra = { name: '个人形象咨询', id: 807 }
  const items = [{ id: 701, name: '化妆培训' }, { id: 707, name: '女子塑形' }, extra]
  for (const feed of [items, [...items, salon]]) {
    const catalog = buildHomeCatalog(feed, [salon, projects[4]])
    assert.deepEqual(catalog.sections.flatMap(group => group.links), [projects[1], projects[7], salon])
    assert.deepEqual(catalog.additional, [extra])
  }
})

test('withdrawn categories have no tappable photo, empty sections disappear', () => {
  const catalog = buildHomeCatalog([projects[5], projects[10], { id: null, name: '主题妆造' }])
  assert.deepEqual(catalog.sections.map(group => group.title), ['Style', 'Life'])
  assert.deepEqual(catalog.sections.flatMap(group => group.photos.map(p => p.id)), [null, 705, null])
  assert.deepEqual(buildHomeCatalog(), { sections: [], additional: [] })
})
