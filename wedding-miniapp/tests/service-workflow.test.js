import test from 'node:test'
import assert from 'node:assert/strict'
import { workflowStore, serviceTime, isDefinitiveActionError } from '../src/lib/service-workflow.js'
function memory() {
  const values = new Map()
  return { getStorageSync: key => values.get(key), setStorageSync: (key, value) => values.set(key, JSON.parse(JSON.stringify(value))), removeStorageSync: key => values.delete(key) }
}
test('uncertain service actions retain one immutable request per customer and inquiry', () => {
  const store = workflowStore(memory()), payload = { requestId: 'a', reason: 'original' }
  store.save(1, 10, 'CHANGE_DATE', payload)
  payload.reason = 'modified'
  assert.equal(store.get(1, 10).payload.reason, 'original')
  assert.equal(store.get(2, 10), null)
  assert.equal(store.get(1, 11), null)
  assert.equal(store.save(1, 10, 'CANCEL', { requestId: 'b' }).payload.requestId, 'a')
  store.clear(1, 10, 'b')
  assert.equal(store.get(1, 10).payload.requestId, 'a')
  store.clear(1, 10, 'a')
  assert.equal(store.get(1, 10), null)
})
test('service timestamps show Beijing calendar and tolerate absent scheduling information', () => {
  assert.equal(serviceTime('2026-10-11T16:00:00Z'), '2026-10-12 00:00')
  assert.equal(serviceTime(null), '待确认')
  assert.equal(serviceTime('not-a-date'), '待确认')
})

import { latestProposal, canAcceptProposal, paymentStageState, requestTypeState } from '../src/lib/service-workflow.js'
const life = () => ({ status: 'OPEN', acceptedQuoteId: 2, quotes: [{ id: 1, versionNo: 1, status: 'SUPERSEDED' }, { id: 2, versionNo: 2, status: 'ACCEPTED', bookingFen: 100, balanceFen: 900 }], schedule: { status: 'CONFIRMED' }, execution: { status: 'PLANNED' }, payments: [], requests: [] })
test('only latest unexpired published proposal can be confirmed', () => {
  const value = life()
  assert.equal(latestProposal(value).id, 2)
  assert.equal(canAcceptProposal(value), false)
  value.quotes[1] = { ...value.quotes[1], status: 'PUBLISHED', validUntil: '2027-01-01T00:00:00Z' }
  assert.equal(canAcceptProposal(value, Date.parse('2026-01-01T00:00:00Z')), true)
  assert.equal(canAcceptProposal(value, Date.parse('2028-01-01T00:00:00Z')), false)
  value.status = 'CANCELLED'
  assert.equal(canAcceptProposal(value, Date.parse('2026-01-01T00:00:00Z')), false)
})
test('stage payment requires accepted proposal, manual schedule, booking first and execution', () => {
  const value = life()
  assert.equal(paymentStageState(value, 'BOOKING').allowed, true)
  assert.equal(paymentStageState(value, 'BALANCE').allowed, false)
  value.schedule.status = 'UNVERIFIED'; assert.equal(paymentStageState(value, 'BOOKING').allowed, false)
  value.schedule.status = 'CONFIRMED'; value.acceptedQuoteId = null; assert.equal(paymentStageState(value, 'BOOKING').allowed, false)
  value.acceptedQuoteId = 2; value.payments = [{ quoteId: 2, stage: 'BOOKING', status: 'PAID' }]
  assert.equal(paymentStageState(value, 'BALANCE').allowed, false)
  value.execution.status = 'IN_PROGRESS'; assert.equal(paymentStageState(value, 'BALANCE').allowed, true)
  value.requests = [{ type: 'CANCEL', status: 'PENDING' }]; assert.equal(paymentStageState(value, 'BALANCE').allowed, false)
})
test('historical quote refunds do not hide a new stage but current refund never silently reopens payment', () => {
  const value = life()
  value.payments = [{ quoteId: 1, stage: 'BOOKING', status: 'REFUNDED' }]
  assert.equal(paymentStageState(value, 'BOOKING').allowed, true)
  value.payments.push({ quoteId: 2, stage: 'BOOKING', status: 'REFUNDED' })
  assert.equal(paymentStageState(value, 'BOOKING').allowed, false)
  value.payments[1].status = 'CLOSED'
  assert.equal(paymentStageState(value, 'BOOKING').allowed, true)
})
test('zero booking is skipped and change/cancel/after-sales follow actual service status', () => {
  const value = life(); value.quotes[1].bookingFen = 0; value.execution.status = 'IN_PROGRESS'
  assert.equal(paymentStageState(value, 'BOOKING').allowed, false)
  assert.equal(paymentStageState(value, 'BALANCE').allowed, true)
  assert.equal(requestTypeState(value, 'RESCHEDULE'), false)
  assert.equal(requestTypeState(value, 'CANCEL'), true)
  assert.equal(requestTypeState(value, 'AFTER_SALES'), false)
  value.status = 'COMPLETED'
  assert.equal(requestTypeState(value, 'CANCEL'), false)
  assert.equal(requestTypeState(value, 'AFTER_SALES'), true)
  value.requests = [{ type: 'AFTER_SALES', status: 'PENDING' }]
  assert.equal(requestTypeState(value, 'AFTER_SALES'), false)
})

test('explicit payment refusal unlocks editing while uncertain transport and authorization keep recovery', () => {
  assert.equal(isDefinitiveActionError({ status: 503, code: 'PAYMENT_UNAVAILABLE' }), true)
  assert.equal(isDefinitiveActionError({ code: 'WECHAT_IDENTITY_REQUIRED' }), true)
  assert.equal(isDefinitiveActionError({ status: 409, code: 'REQUEST_CONFLICT' }), true)
  assert.equal(isDefinitiveActionError({ status: 500 }), false)
  assert.equal(isDefinitiveActionError({ status: 401 }), false)
  assert.equal(isDefinitiveActionError(new Error('network')), false)
})
