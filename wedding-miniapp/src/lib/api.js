import { reactive } from 'vue'
import { createSessionClient } from './session-client'
import { inquiryStorage } from './platform'
let base = import.meta.env.VITE_API_BASE_URL || 'https://vlinkbox.cn/api'
// #ifdef H5
base = import.meta.env.VITE_API_BASE_URL || '/api'
// #endif
base = base.replace(/\/$/, '')
/**
 * 全局登录会话（响应式）：token、user、expiresAt 从本地存储恢复，generation 用于区分登录态切换、作废旧账号的异步结果，notice 存退出/过期提示。
 */
export const session = reactive({
  token: uni.getStorageSync('wedding_mini_token') || '',
  user: uni.getStorageSync('wedding_mini_user') || null,
  expiresAt: uni.getStorageSync('wedding_mini_expires_at') || '',
  generation: 0, notice: '',
})
// 旧版预约提交记录迁移：无归属标记时把旧记录转存到 unknown 名下，避免丢失
function preserveLegacyReservation(storage) {
  const legacy = storage.getStorageSync('wedding_booking_submission')
  if (!legacy) return
  if (storage.getStorageSync('wedding_booking_submission_owner')) return
  storage.setStorageSync('wedding_booking_submission_owner', 'unknown')
  storage.setStorageSync('wedding_reservation_submission_unknown', legacy)
}
preserveLegacyReservation(inquiryStorage)
/**
 * 把后端返回的相对媒体路径拼成可直接给 image 用的完整地址。
 * @param {string} path 接口返回的图片路径，可为 https 绝对地址或以 / 开头的相对路径
 * @returns {string} 完整图片地址；空路径或不合规路径返回空字符串
 */
export function media(path) {
  if (!path) return ''
  if (/^https:\/\//.test(path)) return path
  if (!path.startsWith('/')) return ''
  return base.startsWith('http') ? `${base.match(/^https?:\/\/[^/]+/)[0]}${path}` : path
}
/**
 * 底层请求封装：统一拼 base、带 JSON 头与 Bearer token、20 秒超时，把 uni.request 的 success 原样 resolve。
 * @param {string} path 接口相对路径，如 /public/home
 * @param {string} method HTTP 方法
 * @param {*} data 请求体/查询参数
 * @param {string} token 登录令牌，空字符串表示不带 Authorization
 * @returns {Promise<object>} uni.request 的原始响应（含 statusCode/data）
 */
function transport(path, method, data, token) {
  return new Promise((resolve, reject) => uni.request({
    url: `${base}${path}`, method, data, timeout: 20000,
    header: { 'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) },
    success: resolve,
    fail() { reject(new Error('网络连接失败，请检查网络后重试')) },
  }))
}
/**
 * 微信登录换票：调 uni.login 拿临时 code，再请求后端 /public/wechat/login 换取 accessToken 与用户信息；非微信环境直接抛 WECHAT_LOGIN_UNAVAILABLE。
 * @returns {Promise<object>} 后端登录结果（含 accessToken、user、expiresAt）
 */
async function authenticate() {
  // #ifdef MP-WEIXIN
  const code = await new Promise((resolve, reject) => uni.login({
    provider: 'weixin', timeout: 10000,
    success: r => r.code ? resolve(r.code) : reject(new Error('微信登录未完成，请重试')),
    fail: () => reject(new Error('暂时无法恢复微信登录，请检查网络后重试')),
  }))
  return request('/public/wechat/login', 'POST', { code })
  // #endif
  // #ifndef MP-WEIXIN
  throw Object.assign(new Error('请在微信小程序中登录并预约'), { code: 'WECHAT_LOGIN_UNAVAILABLE' })
  // #endif
}
const client = createSessionClient({
  state: session, transport, authenticate,
  storage: {
    setStorageSync: (key, value) => uni.setStorageSync(key, value),
    removeStorageSync: key => uni.removeStorageSync(key),
  },
})
/**
 * 会话客户端对外能力：request 统一请求、login 登录、logout 退出、ensureLogin 确保已登录、restoreSession 恢复/续期本地会话（实现见 session-client.js）。
 */
export const { request, login, logout, ensureLogin } = client
export const restoreSession = client.restore
/**
 * 把最新用户信息写回会话与本地存储；登录代次已变化（已退出/换号）时拒绝写入，避免旧账号数据串号。
 * @param {object} user 后端返回的用户对象
 * @param {number} [generation] 发起请求时的 session.generation
 * @returns {boolean} 是否写入成功
 */
export function updateSessionUser(user, generation = session.generation) {
  if (!session.token || generation !== session.generation) return false
  session.user = user; uni.setStorageSync('wedding_mini_user', user); return true
}
/**
 * 拉取当前登录用户资料（/auth/me）并同步到 session；未登录返回 null，期间换号则丢弃结果。
 * @returns {Promise<object|null>} 最新用户对象，未登录或登录态已变化时为 null
 */
export async function refreshProfile() {
  const generation = session.generation
  if (!session.token) return null
  const user = await request('/auth/me', 'GET', undefined, true)
  return updateSessionUser(user, generation) ? user : null
}
/**
 * 上传头像文件到 /account/avatar（multipart，字段名 file）；401 时作废当前会话，期间换号则拒绝返回。
 * @param {string} filePath 本地临时文件路径（微信头像或相册选图结果）
 * @returns {Promise<string>} 后端保存后的头像路径 path
 */
export async function uploadAvatar(filePath) {
  const generation = session.generation
  const token = await client.authorize()
  return new Promise((resolve, reject) => uni.uploadFile({
    url: `${base}/account/avatar`, filePath, name: 'file', timeout: 30000,
    header: { Authorization: `Bearer ${token}` },
    success(response) {
      if (generation !== session.generation) return reject(new Error('登录状态已变化，请重新操作'))
      if (response.statusCode === 401) return reject(client.invalidate(token, generation))
      let result
      try { result = JSON.parse(response.data) } catch { return reject(new Error('头像上传失败，请重试')) }
      if (response.statusCode >= 200 && response.statusCode < 300) return resolve(result.path)
      reject(new Error(result.message || '头像上传失败，请重试'))
    },
    fail() { reject(new Error('头像上传失败，请检查网络')) },
  }))
}
/**
 * 统一轻提示：把字符串或 Error 对象的 message 用 toast 展示，兜底文案为「操作失败，请重试」。
 * @param {string|Error} error 要提示的文案或异常
 */
export function notify(error) { uni.showToast({ title: typeof error === 'string' ? error : error?.message || '操作失败，请重试', icon: 'none', duration: 2600 }) }
/**
 * 甄选订单微信支付全流程：先向后端取支付参数，调 uni.requestPayment 拉起收银台，成功后再调 sync 同步订单支付状态；取消支付与待确认分别给出可继续支付的提示。
 * @param {number|string} id 甄选订单 id
 * @returns {Promise<object>} 同步后的订单对象
 */
export async function payShopOrder(id) {
  const generation = session.generation
  const params = await request(`/customer/shop/orders/${id}/pay`, 'POST', {}, true)
  if (generation !== session.generation) throw new Error('登录状态已变化，请重新查看订单后付款')
  // #ifdef MP-WEIXIN
  await new Promise((resolve, reject) => uni.requestPayment({ ...params, success: resolve, fail: error => reject(new Error(error.errMsg?.includes('cancel') ? '已取消付款，可在订单详情继续支付' : '支付结果待确认，请刷新订单')) }))
  if (generation !== session.generation) throw new Error('登录状态已变化，请在原账号查看付款结果')
  return request(`/customer/shop/orders/${id}/sync`, 'POST', {}, true)
  // #endif
  // #ifndef MP-WEIXIN
  throw new Error('请在微信小程序中完成付款')
  // #endif
}
