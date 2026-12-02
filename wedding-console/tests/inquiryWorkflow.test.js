import test from 'node:test'
import assert from 'node:assert/strict'
import { getInquiryWorkflow } from '../src/utils/inquiryWorkflow.js'

const lead = { customerId: 7, assignedAdminId: 9 }
const quote = { id: 20, versionNo: 2, status: 'ACCEPTED', totalFen: 10000, bookingFen: 3000 }
function state(overrides = {}) {
  return { status: 'OPEN', stage: 'READY', acceptedQuoteId: 20, quotes: [{ ...quote }],
    schedule: { status: 'CONFIRMED' }, execution: { status: 'NOT_STARTED' },
    payments: [{ quoteId: 20, stage: 'BOOKING', status: 'PAID' }], requests: [], ...overrides }
}
const inspect = (overrides, owner = lead) => getInquiryWorkflow(state(overrides), owner)
const step = (result, key) => result.steps.find(item => item.key === key)

test('server stages select the corresponding presentation step', () => {
  for (const [stage, expected] of Object.entries({ CONSULTING: 'quote', QUOTED: 'quote', AWAITING_SCHEDULE: 'schedule', AWAITING_BOOKING: 'booking', READY: 'execution', IN_PROGRESS: 'execution', COMPLETED: 'completed', CANCELLED: 'completed' })) {
    assert.equal(inspect({ stage }).current, expected, stage)
  }
})

test('initial consultation permits only publishing, with future steps unavailable', () => {
  const result = inspect({ stage: 'CONSULTING', quotes: [], acceptedQuoteId: null, payments: [], schedule: { status: 'UNVERIFIED' } })
  assert.equal(result.canPublish, true)
  assert.equal(result.canSchedule, false)
  assert.equal(result.canExecute, false)
  assert.deepEqual(result.steps.filter(item => item.available).map(item => item.key), ['quote'])
})

test('expired quotation still permits a replacement, not schedule or execution', () => {
  const result = inspect({ stage: 'QUOTED', acceptedQuoteId: null, quotes: [{ ...quote, status: 'EXPIRED' }], payments: [], schedule: { status: 'UNVERIFIED' } })
  assert.equal(result.currentQuote.status, 'EXPIRED')
  assert.equal(step(result, 'quote').status, '已过期，需修订')
  assert.equal(result.canPublish, true)
  assert.equal(result.canSchedule, false)
  assert.equal(result.canExecute, false)
})

test('accepted quotation unlocks manual scheduling before payment or execution', () => {
  const result = inspect({ stage: 'AWAITING_SCHEDULE', payments: [], schedule: { status: 'UNVERIFIED' } })
  assert.equal(result.canSchedule, true)
  assert.equal(result.canExecute, false)
  assert.equal(step(result, 'booking').available, false)
})

test('zero booking amount skips booking but retains the full balance', () => {
  const result = inspect({ quotes: [{ ...quote, bookingFen: 0 }], payments: [] })
  assert.equal(result.bookingRequired, false)
  assert.equal(result.bookingPaid, true)
  assert.equal(result.balanceRequired, true)
  assert.equal(result.balancePaid, false)
  assert.equal(result.canExecute, true)
  assert.equal(step(result, 'booking').status, '无需预约款')
  assert.equal(inspect({ quotes: [{ ...quote, bookingFen: 0 }], payments: [], execution: { status: 'IN_PROGRESS' } }).canExecute, false)
})

test('full booking payment leaves no balance to collect before completion', () => {
  const result = inspect({ stage: 'IN_PROGRESS', quotes: [{ ...quote, bookingFen: quote.totalFen }], execution: { status: 'IN_PROGRESS' } })
  assert.equal(result.balanceRequired, false)
  assert.equal(result.balancePaid, true)
  assert.equal(result.canExecute, true)
})

test('old-version booking and balance payments never settle the current quote', () => {
  const result = inspect({ stage: 'AWAITING_BOOKING', payments: [
    { quoteId: 19, stage: 'BOOKING', status: 'PAID' },
    { quoteId: 19, stage: 'BALANCE', status: 'PAID' },
  ] })
  assert.equal(result.bookingPaid, false)
  assert.equal(result.balancePaid, false)
  assert.equal(result.canExecute, false)
  assert.deepEqual(result.bookingPayments, [])
  assert.deepEqual(result.balancePayments, [])
})

test('starting execution and completing execution have different financial prerequisites', () => {
  assert.equal(inspect({ execution: { status: 'PLANNED' } }).canExecute, true)
  assert.equal(inspect({ execution: { status: 'IN_PROGRESS' } }).canExecute, false)
  assert.equal(inspect({ execution: { status: 'IN_PROGRESS' }, payments: [
    { quoteId: 20, stage: 'BOOKING', status: 'PAID' }, { quoteId: 20, stage: 'BALANCE', status: 'PAID' },
  ] }).canExecute, true)
})

test('booking refund can rewind stage without hiding existing execution history', () => {
  for (const status of ['REFUND_REQUESTED', 'REFUNDING', 'REFUND_EXCEPTION', 'REFUNDED']) {
    const result = inspect({ stage: 'AWAITING_BOOKING', execution: { status: 'IN_PROGRESS' }, payments: [{ quoteId: 20, stage: 'BOOKING', status }] })
    assert.equal(result.current, 'booking')
    assert.equal(result.bookingPaid, false)
    assert.equal(result.executionStarted, true)
    assert.equal(step(result, 'execution').available, true)
    assert.equal(step(result, 'execution').status, '执行中')
    assert.equal(result.canExecute, false)
    assert.equal(result.canPublish, false)
    assert.equal(result.refundAttention.length, status === 'REFUNDED' ? 0 : 1)
  }
})

test('paid and unresolved refund orders prevent replacement quotes; closed or fully refunded permit them', () => {
  for (const status of ['PAID', 'REFUND_REQUESTED', 'REFUNDING', 'REFUND_EXCEPTION']) {
    assert.equal(inspect({ payments: [{ quoteId: 19, stage: 'BOOKING', status }] }).canPublish, false, status)
  }
  for (const status of ['CLOSED', 'REFUNDED', 'PENDING_PAYMENT']) {
    // Pending payment is checked/closed by the server when publishing.
    assert.equal(inspect({ payments: [{ quoteId: 19, stage: 'BOOKING', status }] }).canPublish, true, status)
  }
})

test('pending cancellation and rescheduling block new quotes and execution, not server-allowed schedule confirmation', () => {
  for (const type of ['CANCEL', 'RESCHEDULE']) {
    const result = inspect({ payments: [], quotes: [{ ...quote, bookingFen: 0 }], requests: [{ id: 1, type, status: 'PENDING' }] })
    assert.equal(result.pendingRequests.length, 1)
    assert.equal(result.canPublish, false)
    assert.equal(result.canExecute, false)
    assert.equal(result.canSchedule, true)
  }
})

test('resolved requests do not remain blockers and after-sales stays independently visible', () => {
  const result = inspect({ payments: [], quotes: [{ ...quote, bookingFen: 0 }], requests: [
    { id: 1, type: 'CANCEL', status: 'REJECTED' }, { id: 2, type: 'RESCHEDULE', status: 'APPROVED' },
    { id: 3, type: 'AFTER_SALES', status: 'PENDING' },
  ] })
  assert.deepEqual(result.pendingRequests.map(item => item.id), [3])
  assert.equal(result.canPublish, true)
  assert.equal(result.canExecute, true)
})

test('terminal status overrides stale stage but preserves request and refund recovery data', () => {
  for (const status of ['COMPLETED', 'CANCELLED']) {
    const result = inspect({ status, stage: 'READY', execution: { status: 'IN_PROGRESS' }, requests: [{ id: 5, type: 'RESCHEDULE', status: 'PENDING' }], payments: [{ quoteId: 20, stage: 'BOOKING', status: 'REFUND_EXCEPTION' }] })
    assert.equal(result.current, 'completed')
    assert.equal(result.terminal, true)
    assert.equal(result.canPublish, false)
    assert.equal(result.canSchedule, false)
    assert.equal(result.canExecute, false)
    assert.equal(step(result, 'execution').available, true)
    assert.equal(result.pendingRequests.length, 1)
    assert.equal(result.refundAttention.length, 1)
    assert.equal(step(result, 'completed').status, status === 'CANCELLED' ? '已取消' : '已完成')
  }
})

test('unassigned owner blocks publishing and anonymous leads cannot mutate business', () => {
  const unassigned = inspect({ payments: [] }, { customerId: 7, assignedAdminId: null })
  assert.equal(unassigned.canPublish, false)
  assert.match(unassigned.quoteBlockedReason, /负责人/)
  const anonymous = inspect({}, { customerId: null, assignedAdminId: 9 })
  assert.equal(anonymous.canPublish, false)
  assert.equal(anonymous.canSchedule, false)
  assert.equal(anonymous.canExecute, false)
})

test('unsorted quote history selects latest active version without modifying input', () => {
  const input = state({ quotes: [{ ...quote, id: 18, versionNo: 1, status: 'SUPERSEDED' }, { ...quote }] })
  const original = structuredClone(input)
  assert.equal(getInquiryWorkflow(input, lead).currentQuote.id, 20)
  assert.deepEqual(input, original)
  assert.doesNotThrow(() => getInquiryWorkflow())
})
