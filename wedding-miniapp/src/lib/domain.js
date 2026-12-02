export const statuses = { PENDING_PAYMENT: '待付款', PAID: '已付款', CLOSED: '已关闭', REFUND_REQUESTED: '退款待处理', REFUNDING: '退款中', REFUNDED: '已退款', REFUND_EXCEPTION: '退款处理中，请联系商家' }
export const progresses = { NEW: '待联系', CONTACTING: '沟通中', CONFIRMED: '服务已确认', COMPLETED: '服务完成' }
export function money(fen) { return (Number(fen || 0) / 100).toFixed(2) }
export function requestId() { return `r_${Date.now().toString(36)}_${Math.random().toString(36).slice(2)}_${Math.random().toString(36).slice(2)}` }
export function dateToday() { const now = new Date(); return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}` }
export function validateBooking(form, accepted, today = dateToday()) {
  if (!form.serviceId) return '请选择服务类型'
  if (!form.contactName?.trim()) return '请填写联系人'
  if (!/^1\d{10}$/.test(form.contactPhone || '')) return '请填写正确的手机号'
  if (!form.eventDate || form.eventDate < today) return '请选择今天或之后的活动日期'
  if (!form.locationText?.trim()) return '请填写活动城市或场地'
  if (!accepted) return '请阅读并同意收款及退改约定'
  return ''
}
export function isPayable(order, now = Date.now()) { return order?.status === 'PENDING_PAYMENT' && Date.parse(order.expiresAt) > now }
export function chinaTime(value) { return new Date(Date.parse(value) + 8 * 3600000).toISOString().replace('T', ' ').slice(0, 16) }
