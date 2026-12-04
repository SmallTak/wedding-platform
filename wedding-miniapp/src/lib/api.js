import { reactive } from 'vue'
import { createSessionClient } from './session-client'
import { preserveLegacyReservation } from './inquiries'
import { inquiryStorage } from './platform'
let base = import.meta.env.VITE_API_BASE_URL || 'https://vlinkbox.cn/api'
// #ifdef H5
base = import.meta.env.VITE_API_BASE_URL || '/api'
// #endif
base = base.replace(/\/$/, '')
export const session = reactive({
  token: uni.getStorageSync('wedding_mini_token') || '',
  user: uni.getStorageSync('wedding_mini_user') || null,
  expiresAt: uni.getStorageSync('wedding_mini_expires_at') || '',
  generation: 0, notice: '',
})
preserveLegacyReservation(inquiryStorage)
export function media(path) {
  if (!path) return ''
  if (/^https:\/\//.test(path)) return path
  if (!path.startsWith('/')) return ''
  return base.startsWith('http') ? `${base.match(/^https?:\/\/[^/]+/)[0]}${path}` : path
}
function transport(path, method, data, token) {
  return new Promise((resolve, reject) => uni.request({
    url: `${base}${path}`, method, data, timeout: 20000,
    header: { 'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) },
    success: resolve,
    fail() { reject(new Error('网络连接失败，请检查网络后重试')) },
  }))
}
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
export const { request, login, logout, ensureLogin } = client
export const restoreSession = client.restore
export function updateSessionUser(user, generation = session.generation) {
  if (!session.token || generation !== session.generation) return false
  session.user = user; uni.setStorageSync('wedding_mini_user', user); return true
}
export async function refreshProfile() {
  const generation = session.generation
  if (!session.token) return null
  const user = await request('/auth/me', 'GET', undefined, true)
  return updateSessionUser(user, generation) ? user : null
}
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
export function notify(error) { uni.showToast({ title: typeof error === 'string' ? error : error?.message || '操作失败，请重试', icon: 'none', duration: 2600 }) }
export function viewOrder(no, pay = false) { uni.navigateTo({ url: `/pages/order/index?no=${encodeURIComponent(no)}${pay ? '&pay=1' : ''}` }) }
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
export async function payOrder(no) {
  // #ifdef MP-WEIXIN
  const generation = session.generation
  const params = await request(`/customer/reservations/${no}/payment`, 'POST', {}, true)
  if (generation !== session.generation) throw new Error('登录状态已变化，请重新查看订单后付款')
  await new Promise((resolve, reject) => uni.requestPayment({ ...params, success: resolve, fail: error => reject(new Error(error.errMsg?.includes('cancel') ? '已取消付款，可在预约详情继续支付' : '支付结果待确认，请刷新订单')) }))
  if (generation !== session.generation) throw new Error('登录状态已变化，请在原账号查看付款结果')
  return request(`/customer/reservations/${no}/sync`, 'POST', {}, true)
  // #endif
  // #ifndef MP-WEIXIN
  throw new Error('请在微信小程序中完成付款')
  // #endif
}
