// Pending customer actions are immutable and scoped to both customer and inquiry.
export function workflowStore(storage) {
  const key = (owner, inquiryId) => `wedding_service_action_${owner}_${inquiryId}`
  return {
    get(owner, inquiryId) {
      if (owner == null || !inquiryId) return null
      const value = storage.getStorageSync(key(owner, inquiryId))
      return value && String(value.ownerId) === String(owner) && String(value.inquiryId) === String(inquiryId) ? value : null
    },
    save(owner, inquiryId, action, payload) {
      if (owner == null || !inquiryId) throw new Error('请登录后再操作')
      const previous = this.get(owner, inquiryId)
      if (previous) return previous
      const value = JSON.parse(JSON.stringify({ ownerId: owner, inquiryId, action, payload }))
      storage.setStorageSync(key(owner, inquiryId), value)
      return value
    },
    clear(owner, inquiryId, requestId) {
      const current = this.get(owner, inquiryId)
      if (current && current.payload.requestId === requestId) storage.removeStorageSync(key(owner, inquiryId))
    },
  }
}
export function serviceTime(value) {
  if (!value || !Number.isFinite(Date.parse(value))) return '待确认'
  return new Date(Date.parse(value) + 8 * 3600000).toISOString().replace('T', ' ').slice(0, 16)
}
export function isDefinitiveActionError(error) {
  return [400, 403, 404, 409, 422].includes(error?.status)
    || ['PAYMENT_UNAVAILABLE', 'WECHAT_IDENTITY_REQUIRED', 'REQUEST_CONFLICT'].includes(error?.code)
}
export function viewService(inquiryId) {
  uni.navigateTo({ url: `/pages/service/index?inquiryId=${encodeURIComponent(inquiryId)}` })
}
export const serviceStages = { CONSULTING: '需求沟通中', QUOTED: '请确认方案', AWAITING_SCHEDULE: '等待人工核实档期', AWAITING_BOOKING: '待支付预约款', READY: '准备执行', IN_PROGRESS: '服务执行中', COMPLETED: '服务已完成', CANCELLED: '服务已取消' }
export const quoteStatuses = { PUBLISHED: '待确认', ACCEPTED: '已确认', SUPERSEDED: '已被新版本替代', EXPIRED: '已过有效期' }
export const requestStatuses = { PENDING: '待处理', APPROVED: '已处理', REJECTED: '未通过' }
export const executionStatuses = { NOT_STARTED: '待安排', PLANNED: '执行已安排', IN_PROGRESS: '执行中', COMPLETED: '服务已完成' }
export function latestProposal(lifecycle) {
  return [...(lifecycle?.quotes || [])].sort((a, b) => b.versionNo - a.versionNo)[0] || null
}
export function canAcceptProposal(lifecycle, now = Date.now()) {
  const quote = latestProposal(lifecycle)
  return lifecycle?.status === 'OPEN' && quote?.status === 'PUBLISHED' && Date.parse(quote.validUntil) > now
}
export function paymentStageState(lifecycle, stage) {
  const quote = lifecycle?.quotes?.find(item => item.id === lifecycle.acceptedQuoteId)
  if (lifecycle?.status !== 'OPEN') return { allowed: false, reason: '当前服务状态不支持新增付款。' }
  if (!quote) return { allowed: false, reason: '请先确认最新方案。' }
  if (lifecycle.schedule?.status !== 'CONFIRMED') return { allowed: false, reason: '等待团队人工核实档期后开放付款。' }
  if (lifecycle.requests?.some(item => item.type === 'CANCEL' && item.status === 'PENDING')) return { allowed: false, reason: '取消申请处理中，暂停新增付款。' }
  const orders = (lifecycle.payments || []).filter(item => item.quoteId === quote.id)
  const amount = stage === 'BOOKING' ? quote.bookingFen : quote.balanceFen
  if (!amount) return { allowed: false, reason: '本方案无需支付此阶段款项。' }
  const order = orders.find(item => item.stage === stage && item.status !== 'CLOSED')
  if (order) return { allowed: false, order, reason: order.blockedReason || '已有此阶段付款记录，请在该记录中继续操作。' }
  if (stage === 'BALANCE') {
    if (quote.bookingFen > 0 && !orders.some(item => item.stage === 'BOOKING' && item.status === 'PAID')) return { allowed: false, reason: '需先完成预约款付款。' }
    if (!['IN_PROGRESS', 'COMPLETED'].includes(lifecycle.execution?.status)) return { allowed: false, reason: '执行开始后开放尾款。' }
  }
  return { allowed: true, amount }
}
export function requestTypeState(lifecycle, type) {
  if (!lifecycle) return false
  if (lifecycle.requests?.some(item => item.type === type && item.status === 'PENDING')) return false
  if (type === 'AFTER_SALES') return ['COMPLETED', 'CANCELLED'].includes(lifecycle.status)
  if (lifecycle.status !== 'OPEN') return false
  return type === 'CANCEL' || (type === 'RESCHEDULE' && !!lifecycle.acceptedQuoteId && !['IN_PROGRESS', 'COMPLETED'].includes(lifecycle.execution?.status))
}
