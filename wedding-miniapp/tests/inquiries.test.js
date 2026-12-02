import test from 'node:test'
import assert from 'node:assert/strict'
import { inquiryToday, inquiryErrors, inquiryStore, preserveLegacyReservation, legacyReservation, unknownLegacyRequest } from '../src/lib/inquiries.js'
const memory = () => {
  const values = new Map()
  return { getStorageSync: key => values.get(key), setStorageSync: (key, value) => values.set(key, JSON.parse(JSON.stringify(value))), removeStorageSync: key => values.delete(key) }
}
test('free inquiry accepts unknown date/place while keeping contact and service validation', () => {
  const form = { serviceId: 'wedding', contactName: '林女士', contactPhone: '13800000000', eventDate: '', locationText: '', requirements: '' }
  assert.deepEqual(inquiryErrors(form, '2026-10-11'), {})
  assert.ok(inquiryErrors({ ...form, contactPhone: '123' }, '2026-10-11').contactPhone)
  assert.ok(inquiryErrors({ ...form, eventDate: '2026-10-10' }, '2026-10-11').eventDate)
})
test('unknown-result snapshots retain the request id and immutable references per account', () => {
  const storage = memory(), store = inquiryStore(storage)
  const payload = { requestId: 'request_123456789012', referenceIds: [12], contactName: 'A' }
  const references = [{ id: 12, title: '原作品标题' }]
  store.savePending(1, payload, references); payload.referenceIds.push(13); references[0].title = '后来修改的标题'
  assert.deepEqual(store.pending(1).referenceIds, [12])
  assert.equal(store.pending(1).requestId, 'request_123456789012')
  assert.equal(store.pendingReferences(1)[0].title, '原作品标题')
  assert.deepEqual(store.pendingReferences(2), [])
  assert.equal(store.pending(2), null); assert.equal(store.pending(null), null)
  store.savePending(2, { requestId: 'request_987654321012', referenceIds: [] })
  store.clearPending(1)
  assert.equal(store.pending(2).requestId, 'request_987654321012')
})
test('saved drafts cannot overwrite another account or an anonymous draft', () => {
  const store = inquiryStore(memory())
  store.saveDraft(null, { contactName: 'guest' }); store.saveDraft(1, { contactName: 'A' }); store.saveDraft(2, { contactName: 'B' })
  store.clearDraft(1)
  assert.equal(store.draft(1), null); assert.equal(store.draft(2).contactName, 'B'); assert.equal(store.draft(null).contactName, 'guest')
})
test('unowned legacy payment submissions are preserved but never bound to the current login', () => {
  const storage = memory(), old = { requestId: 'old_request_12345678', contactName: 'original account', referenceIds: [1] }
  storage.setStorageSync('wedding_booking_submission', old)
  preserveLegacyReservation(storage, 42)
  assert.equal(legacyReservation(storage, 42), null)
  assert.equal(unknownLegacyRequest(storage), old.requestId)
  assert.deepEqual(storage.getStorageSync('wedding_reservation_submission_unknown'), old)
  preserveLegacyReservation(storage, 99)
  assert.equal(legacyReservation(storage, 99), null)
})

test('inquiry dates use Beijing calendar across midnight regardless of device timezone', () => {
  assert.equal(inquiryToday(new Date('2026-10-11T15:59:59Z')), '2026-10-11')
  assert.equal(inquiryToday(new Date('2026-10-11T16:00:00Z')), '2026-10-12')
})
