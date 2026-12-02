export function inquiryToday(now = new Date()) {
  return new Date(now.getTime() + 8 * 60 * 60 * 1000).toISOString().slice(0, 10)
}
export const inquiryStatuses = { NEW: '需求已收到', CONTACTED: '已联系', FOLLOWING: '沟通中', COMPLETED: '本次沟通已结束', INVALID: '需求已关闭' }
export const inquiryNextSteps = {
  NEW: '我们已收到需求，接下来会根据你留下的电话联系沟通。提交需求不代表档期或服务已确认。',
  CONTACTED: '请留意团队与你确认的沟通安排；日期、场地和方案仍需双方确认。',
  FOLLOWING: '正在沟通服务方案，请查看下方最新消息和沟通记录。',
  COMPLETED: '本次需求跟进已完成，具体服务安排以双方确认的方案为准。',
  INVALID: '本次需求跟进已结束。如有新的计划，可以重新提交需求。',
}
export const inquiryDefaults = () => ({ serviceId: '', contactName: '', contactPhone: '', eventDate: '', locationText: '', requirements: '' })
export function inquiryErrors(form, today) {
  const errors = {}
  if (!form.serviceId) errors.serviceId = '请选择需要的服务'
  if (!form.contactName?.trim()) errors.contactName = '请填写方便我们称呼你的联系人'
  if (!/^1\d{10}$/.test(form.contactPhone || '')) errors.contactPhone = '请填写 11 位有效手机号'
  if (form.eventDate && form.eventDate < today) errors.eventDate = '请选择今天或之后的日期，也可以选择日期待定'
  return errors
}
export function inquiryStore(storage) {
  const key = (kind, owner) => `wedding_inquiry_${kind}_${owner == null ? 'guest' : String(owner)}`
  return {
    draft: owner => storage.getStorageSync(key('draft', owner)) || null,
    saveDraft: (owner, draft) => storage.setStorageSync(key('draft', owner), { ...draft }),
    clearDraft: owner => storage.removeStorageSync(key('draft', owner)),
    pending(owner) {
      if (owner == null) return null
      const saved = storage.getStorageSync(key('pending', owner))
      return saved && String(saved.ownerId) === String(owner) ? saved.payload : null
    },
    pendingReferences(owner) {
      const saved = storage.getStorageSync(key('pending', owner))
      return owner != null && String(saved?.ownerId) === String(owner) ? saved.references || [] : []
    },
    savePending(owner, payload, references = []) {
      if (owner == null) throw new Error('提交需求前请先登录')
      storage.setStorageSync(key('pending', owner), { ownerId: String(owner), payload: { ...payload, referenceIds: [...payload.referenceIds] }, references: payload.referenceIds.map(id => ({ id, title: references.find(item => item.id === id)?.title || `参考作品 #${id}` })) })
    },
    clearPending: owner => storage.removeStorageSync(key('pending', owner)),
  }
}
// Preserve old payment submissions separately; never assign them to a later account.
export function preserveLegacyReservation(storage) {
  const legacy = storage.getStorageSync('wedding_booking_submission')
  if (!legacy) return
  const marker = storage.getStorageSync('wedding_booking_submission_owner')
  if (marker) return
  const binding = 'unknown'
  storage.setStorageSync('wedding_booking_submission_owner', binding)
  storage.setStorageSync(`wedding_reservation_submission_${binding}`, legacy)
}
export function unknownLegacyRequest(storage) {
  const value = storage.getStorageSync('wedding_reservation_submission_unknown')
  return /^[A-Za-z0-9_-]{16,64}$/.test(value?.requestId || '') ? value.requestId : ''
}
export function legacyReservation(storage, owner) {
  return owner == null ? null : storage.getStorageSync(`wedding_reservation_submission_${owner}`) || null
}
export function viewInquiry(id, submitted = false) {
  uni.navigateTo({ url: `/pages/inquiry/index?id=${encodeURIComponent(id)}${submitted ? '&submitted=1' : ''}` })
}
