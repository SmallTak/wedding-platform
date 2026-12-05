/**
 * 甄选/预约订单状态码到中文文案的映射（待付款、已付款、退款各阶段等）。
 */
export const statuses = { PENDING_PAYMENT: '待付款', PAID: '已付款', CLOSED: '已关闭', REFUND_REQUESTED: '退款待处理', REFUNDING: '退款中', REFUNDED: '已退款', REFUND_EXCEPTION: '退款处理中，请联系商家' }
/**
 * 服务跟进进度码到中文文案的映射（待联系、沟通中、服务已确认、服务完成）。
 */
export const progresses = { NEW: '待联系', CONTACTING: '沟通中', CONFIRMED: '服务已确认', COMPLETED: '服务完成' }
/**
 * 把分转成元并保留两位小数（本文件口径为「分」，与 cart.js 的元口径不同，勿混用）。
 * @param {number|string} fen 金额（分）
 * @returns {string} 元金额字符串
 */
export function money(fen) { return (Number(fen || 0) / 100).toFixed(2) }
/**
 * 生成前端请求幂等 id：时间戳 36 进制 + 两段随机串拼接。
 * @returns {string} 如 r_xxxx_yyyy_zzzz
 */
export function requestId() { return `r_${Date.now().toString(36)}_${Math.random().toString(36).slice(2)}_${Math.random().toString(36).slice(2)}` }
/**
 * 取本地今天日期，格式 YYYY-MM-DD（补零）。
 * @returns {string} 今天日期
 */
export function dateToday() { const now = new Date(); return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}` }
/**
 * 预约表单校验：依次检查服务类型、联系人、11 位手机号、活动日期不早于今天、活动地点、是否同意约定。
 * @param {object} form 表单（含 serviceId、contactName、contactPhone、eventDate、locationText）
 * @param {boolean} accepted 是否勾选同意收款及退改约定
 * @param {string} [today] 基准日期，默认今天
 * @returns {string} 首条错误文案，全部通过返回空字符串
 */
export function validateBooking(form, accepted, today = dateToday()) {
  if (!form.serviceId) return '请选择服务类型'
  if (!form.contactName?.trim()) return '请填写联系人'
  if (!/^1\d{10}$/.test(form.contactPhone || '')) return '请填写正确的手机号'
  if (!form.eventDate || form.eventDate < today) return '请选择今天或之后的活动日期'
  if (!form.locationText?.trim()) return '请填写活动城市或场地'
  if (!accepted) return '请阅读并同意收款及退改约定'
  return ''
}
/**
 * 判断订单当前是否可支付：状态为待付款且未超过 expiresAt。
 * @param {object} order 订单对象
 * @param {number} [now] 当前时间戳，默认 Date.now()
 * @returns {boolean} 是否可支付
 */
export function isPayable(order, now = Date.now()) { return order?.status === 'PENDING_PAYMENT' && Date.parse(order.expiresAt) > now }
/**
 * 把时间值按 UTC+8 格式化为 "YYYY-MM-DD HH:mm"（先加 8 小时再取 ISO 前 16 位）。
 * @param {string|number} value 可被 Date.parse 解析的时间
 * @returns {string} 中国时区时间字符串
 */
export function chinaTime(value) { return new Date(Date.parse(value) + 8 * 3600000).toISOString().replace('T', ' ').slice(0, 16) }
