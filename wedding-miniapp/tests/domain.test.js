import test from 'node:test'
import assert from 'node:assert/strict'
import { money, validateBooking, isPayable, requestId } from '../src/lib/domain.js'
const form = { serviceId: 'wedding', contactName: '客户', contactPhone: '13800000000', eventDate: '2027-01-01', locationText: '杭州' }
test('requires explicit consent and valid contact/date before submitting payable reservation', () => {
  assert.equal(validateBooking(form, true, '2026-10-08'), '')
  assert.match(validateBooking(form, false, '2026-10-08'), /约定/)
  assert.match(validateBooking({ ...form, contactPhone: '13800' }, true, '2026-10-08'), /手机号/)
  assert.match(validateBooking({ ...form, eventDate: '2026-10-07' }, true, '2026-10-08'), /日期/)
})
test('money uses integer fen and paid/refunded/expired orders are not payable', () => {
  assert.equal(money(10001), '100.01')
  const now = Date.parse('2026-10-08T12:00:00Z'), expiresAt = '2026-10-08T12:30:00Z'
  for (const status of ['PAID', 'REFUNDING', 'REFUNDED', 'CLOSED']) assert.equal(isPayable({ status, expiresAt }, now), false)
  assert.equal(isPayable({ status: 'PENDING_PAYMENT', expiresAt }, now), true)
  assert.equal(isPayable({ status: 'PENDING_PAYMENT', expiresAt }, now + 1800001), false)
})
test('submission identifiers satisfy backend length and alphabet constraints', () => {
  const ids = Array.from({ length: 100 }, requestId)
  assert.equal(new Set(ids).size, 100)
  for (const id of ids) assert.match(id, /^[a-zA-Z0-9_-]{16,64}$/)
})
