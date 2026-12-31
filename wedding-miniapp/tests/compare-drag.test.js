import test from 'node:test'
import assert from 'node:assert/strict'
import { createRequire } from 'node:module'

const drag = createRequire(import.meta.url)('../src/components/compare-drag.wxs')

function slider() {
  const state = {}
  const style = {}
  const owner = { getState: () => state }
  const instance = { setStyle: next => Object.assign(style, next) }
  const currentTarget = { dataset: { left: '20', width: '300' } }
  function send(type, x, y, multi = false) {
    const point = { clientX: x, clientY: y }
    const touches = type === 'end' ? [] : multi ? [point, point] : [point]
    return drag[type]({ instance, currentTarget, touches, changedTouches: [point] }, owner)
  }
  return { style, send }
}

test('horizontal comparison consumes the drag, clamps both edges and affects only one photo pair', () => {
  const first = slider(), second = slider()
  first.send('start', 170, 200)
  assert.equal(first.send('move', 0, 204), false)
  assert.equal(first.style['--split'], '0%')
  assert.equal(first.style['--hint'], 'block')
  assert.equal(first.send('move', 350, 390), false)
  assert.equal(first.style['--split'], '100%')
  assert.equal(first.style['--hint'], 'none')
  first.send('end', 245, 390)
  assert.equal(first.style['--split'], '75%')
  assert.deepEqual(second.style, {})
})

test('vertical scrolling never moves the split, including diagonal drift and a fast release', () => {
  const { send, style } = slider()
  send('start', 80, 300)
  assert.notEqual(send('move', 81, 290), false)
  assert.notEqual(send('move', 250, 265), false)
  send('end', 250, 265)
  send('start', 80, 300)
  send('end', 80, 40)
  assert.deepEqual(style, {})
})

test('taps move the split but cancelled and multi-touch gestures cannot finish as taps', () => {
  const { send, style } = slider()
  send('start', 95, 240)
  send('end', 95, 240)
  assert.equal(style['--split'], '25%')
  send('start', 280, 230)
  send('cancel')
  send('end', 280, 230)
  send('start', 225, 200)
  send('move', 260, 200, true)
  send('end', 260, 200)
  assert.equal(style['--split'], '25%')
})
